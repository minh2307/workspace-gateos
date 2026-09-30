#!/usr/bin/env python3
"""Independent runtime, accuracy, security and performance verification for SmartPark BI."""

from __future__ import annotations

import argparse
import concurrent.futures
import json
import os
import subprocess
import sys
import time
from decimal import Decimal, InvalidOperation
from pathlib import Path
from typing import Any


os.environ.setdefault("METABASE_URL", "http://localhost:3001")
sys.path.insert(0, str(Path(__file__).resolve().parent))
import provision  # noqa: E402


ROOT = Path(__file__).resolve().parents[1]
READER_USER = os.environ["ANALYTICS_DB_READER_USER"]
READER_PASSWORD = os.environ["ANALYTICS_DB_READER_PASSWORD"]
ANALYTICS_DB = os.environ.get("ANALYTICS_DB_NAME", "smartpark_analytics")


KPI_SQL = {
    "Revenue Today": "SELECT COALESCE(gross_revenue,0) FROM analytics.daily_revenue WHERE date_key=TO_CHAR(CURRENT_DATE,'YYYYMMDD')::int",
    "Revenue This Month": "SELECT COALESCE(SUM(dr.gross_revenue),0) FROM analytics.daily_revenue dr JOIN analytics.dim_date d USING(date_key) WHERE DATE_TRUNC('month',d.calendar_date)=DATE_TRUNC('month',CURRENT_DATE)",
    "Average Order Value": "SELECT COALESCE(average_order,0) FROM analytics.vw_analytics_kpi",
    "Visitors Today — Check-in": "SELECT COALESCE(visitor_count,0) FROM analytics.daily_visitors WHERE date_key=TO_CHAR(CURRENT_DATE,'YYYYMMDD')::int",
    "Peak Check-in Hour": "SELECT COALESCE(peak_hour,0) FROM analytics.vw_analytics_kpi",
    "Revenue by Park": "SELECT COALESCE((SELECT p.park_name FROM analytics.park_revenue pr JOIN analytics.dim_park p USING(park_key) GROUP BY p.park_name ORDER BY SUM(pr.gross_revenue) DESC,p.park_name LIMIT 1),'No data')",
    "Top Ticket Type": "SELECT COALESCE((SELECT tt.ticket_type_name FROM analytics.ticket_sales_summary ts JOIN analytics.dim_ticket_type tt USING(ticket_type_key) GROUP BY tt.ticket_type_name ORDER BY SUM(ts.tickets_sold) DESC,tt.ticket_type_name LIMIT 1),'No data')",
    "Incident Rate": "SELECT COALESCE(incident_rate,0) FROM analytics.vw_analytics_kpi",
    "Maintenance Count": "SELECT COALESCE(maintenance_frequency,0) FROM analytics.vw_analytics_kpi",
}


def psql(sql: str) -> subprocess.CompletedProcess[str]:
    env = os.environ.copy()
    command = [
        "docker", "compose", "exec", "-T", "-e", f"PGPASSWORD={READER_PASSWORD}",
        "postgres-analytics", "psql", "-U", READER_USER, "-d", ANALYTICS_DB,
        "-Atq", "-v", "ON_ERROR_STOP=1", "-c", sql,
    ]
    return subprocess.run(command, cwd=ROOT, env=env, text=True, capture_output=True, check=False)


def scalar_sql(sql: str) -> str:
    result = psql(sql)
    if result.returncode != 0:
        raise RuntimeError("Direct warehouse SELECT failed for metabase_reader")
    return result.stdout.strip().splitlines()[0] if result.stdout.strip() else ""


def as_decimal(value: Any) -> Decimal | None:
    try:
        return Decimal(str(value))
    except (InvalidOperation, ValueError):
        return None


def values_match(expected: str, actual: Any) -> tuple[bool, str]:
    expected_number = as_decimal(expected)
    actual_number = as_decimal(actual)
    if expected_number is not None and actual_number is not None:
        difference = abs(expected_number - actual_number)
        return difference <= Decimal("0.0001"), str(difference)
    return str(expected) == str(actual), "0" if str(expected) == str(actual) else "n/a"


def login() -> provision.MetabaseApi:
    last_error: Exception | None = None
    for _ in range(90):
        api = provision.MetabaseApi(os.environ["METABASE_URL"].rstrip("/"))
        try:
            properties = api.get("/api/session/properties")
            provision.setup_and_login(api, properties)
            return api
        except Exception as error:
            last_error = error
            time.sleep(2)
    raise RuntimeError("Metabase did not restore an authenticated metadata connection") from last_error


def query_card(api: provision.MetabaseApi, card_id: int, parameters: list[dict[str, Any]] | None = None) -> dict[str, Any]:
    return api.post(f"/api/card/{card_id}/query", {"parameters": parameters} if parameters else {})


def query_card_with_retry(api: provision.MetabaseApi, card_id: int) -> dict[str, Any]:
    last_error: Exception | None = None
    for _ in range(3):
        try:
            return query_card(api, card_id)
        except Exception as error:
            last_error = error
            time.sleep(0.25)
    raise RuntimeError("Dashboard card query did not recover") from last_error


def first_value(result: dict[str, Any]) -> Any:
    rows = result.get("data", {}).get("rows", [])
    return rows[0][0] if rows and rows[0] else None


def setting_value(api: provision.MetabaseApi, name: str) -> Any:
    value = api.get(f"/api/setting/{name}")
    if isinstance(value, dict):
        value = value.get("value")
    if value == "true":
        return True
    if value == "false":
        return False
    return value


def verify(evidence_path: Path, label: str) -> dict[str, Any]:
    api = login()
    cards = provision.list_items(api.get("/api/card?f=all"))
    dashboards = provision.list_items(api.get("/api/dashboard"))
    card_by_name = {card["name"]: card for card in cards}
    dashboard_by_name = {dashboard["name"]: dashboard for dashboard in dashboards}

    required_dashboards = [spec.name for spec in provision.dashboard_specs()]
    missing_dashboards = sorted(set(required_dashboards) - set(dashboard_by_name))
    expected_questions = sum(len(spec.questions) for spec in provision.dashboard_specs())

    all_question_failures: list[dict[str, str]] = []
    all_question_timings: dict[str, float] = {}
    for spec in provision.dashboard_specs():
        for question in spec.questions:
            card = next((item for item in cards if item.get("name") == question.name and
                         item.get("collection_id") is not None), None)
            if not card:
                all_question_failures.append({"question": question.name, "error": "missing"})
                continue
            started = time.monotonic()
            try:
                query_card(api, int(card["id"]))
            except Exception as error:  # sanitized: endpoint error only, no credentials
                all_question_failures.append({"question": question.name, "error": str(error)[:300]})
            all_question_timings[question.name] = round(time.monotonic() - started, 4)

    accuracy: list[dict[str, Any]] = []
    for name, sql in KPI_SQL.items():
        expected = scalar_sql(sql)
        result = query_card(api, int(card_by_name[name]["id"]))
        actual = first_value(result)
        matched, difference = values_match(expected, actual)
        accuracy.append({"kpi": name, "postgresql_value": expected, "metabase_value": actual,
                         "difference": difference, "result": "PASS" if matched else "FAIL"})

    today = scalar_sql("SELECT CURRENT_DATE::text")
    filter_parameters = [
        {"type": "date/single", "target": ["variable", ["template-tag", "start_date"]], "value": today},
        {"type": "date/single", "target": ["variable", ["template-tag", "end_date"]], "value": today},
    ]
    filtered_result = query_card(api, int(card_by_name["Revenue by Day"]["id"]), filter_parameters)
    filtered_rows = filtered_result.get("data", {}).get("rows", [])
    filter_pass = all(str(row[0])[:10] == today for row in filtered_rows)

    executive_id = int(dashboard_by_name["SmartPark Executive Overview"]["id"])
    executive = api.get(f"/api/dashboard/{executive_id}")
    executive_card_ids = [int(item["card_id"]) for item in executive.get("dashcards", []) if item.get("card_id")]
    started = time.monotonic()
    with concurrent.futures.ThreadPoolExecutor(max_workers=4) as executor:
        futures = [executor.submit(query_card_with_retry, api, card_id) for card_id in executive_card_ids]
        executive_failures = sum(1 for future in futures if future.exception() is not None)
    executive_load_seconds = round(time.monotonic() - started, 4)

    dashboard_evidence: dict[str, Any] = {}
    mapping_total = 0
    drill_total = 0
    for name in required_dashboards:
        detail = api.get(f"/api/dashboard/{int(dashboard_by_name[name]['id'])}")
        mappings = sum(len(item.get("parameter_mappings") or []) for item in detail.get("dashcards", []))
        drills = sum(1 for item in detail.get("dashcards", [])
                     if (item.get("visualization_settings") or {}).get("click_behavior", {}).get("type") == "link")
        mapping_total += mappings
        drill_total += drills
        dashboard_evidence[name] = {"cards": len(detail.get("dashcards", [])),
                                    "filters": len(detail.get("parameters", [])),
                                    "parameter_mappings": mappings, "drill_links": drills}

    select_result = psql("SELECT COUNT(*) FROM analytics.fact_payments")
    write_probes = {
        "INSERT": "BEGIN; INSERT INTO analytics.dim_park(park_id,park_name) VALUES('__metabase_probe__','probe'); ROLLBACK;",
        "UPDATE": "BEGIN; UPDATE analytics.dim_park SET park_name='probe' WHERE park_key=0; ROLLBACK;",
        "DELETE": "BEGIN; DELETE FROM analytics.dim_park WHERE park_key=0; ROLLBACK;",
        "DROP": "BEGIN; DROP TABLE analytics.daily_revenue; ROLLBACK;",
        "CREATE_TABLE": "BEGIN; CREATE TABLE analytics.metabase_write_probe(id integer); ROLLBACK;",
    }
    denied_writes = {operation: psql(sql).returncode != 0 for operation, sql in write_probes.items()}

    databases = provision.list_items(api.get("/api/database"))
    analytics_database = next(item for item in databases if item.get("name") == "SmartPark Analytics")
    database_detail = api.get(f"/api/database/{int(analytics_database['id'])}")
    data_graph = api.get("/api/permissions/graph")
    collection_graph = api.get("/api/collection/graph")
    groups = {item["name"]: int(item["id"]) for item in provision.list_items(api.get("/api/permissions/group"))}
    analytics_permissions = {name: data_graph.get("groups", {}).get(str(group_id), {}).get(str(analytics_database["id"]), {})
                             for name, group_id in groups.items()}
    collection_items = provision.list_items(api.get("/api/collection?tree=true&exclude-archived=true"))
    target_collection_ids = {item["name"]: int(item["id"]) for item in collection_items
                             if item.get("name") == "SmartPark BI" or str(item.get("name", ""))[:3] in
                             {"01 ", "02 ", "03 ", "04 ", "05 ", "06 ", "07 ", "08 "}}
    collection_permissions = {
        group_name: {
            collection_name: collection_graph.get("groups", {}).get(str(group_id), {}).get(str(collection_id))
            for collection_name, collection_id in target_collection_ids.items()
        }
        for group_name, group_id in groups.items()
        if group_name in {"Administrators", "All Users", "Executives", "Park Managers", "Operations", "Analysts"}
    }
    data_permissions_valid = all(
        analytics_permissions.get(name, {}).get("create-queries", "no") == expected
        for name, expected in {
            "All Users": "no", "Executives": "no", "Park Managers": "no", "Operations": "no",
            "Analysts": "query-builder-and-native", "Administrators": "query-builder-and-native",
        }.items()
    )
    collection_permissions_valid = (
        all(value in (None, "none") for value in collection_permissions.get("All Users", {}).values())
        and all(value == "write" for value in collection_permissions.get("Administrators", {}).values())
        and all(collection_permissions.get(name, {}).get("SmartPark BI") == "read"
                for name in ("Executives", "Park Managers", "Operations"))
        and all(value == "write" for value in collection_permissions.get("Analysts", {}).values())
    )

    forbidden_pii = ("full_name", "email", "phone", "address", "customer_id", "user_id")
    pii_findings = []
    for card in cards:
        native_sql = ((card.get("dataset_query") or {}).get("native") or {}).get("query", "").lower()
        selected_prefix = native_sql.split(" from ", 1)[0]
        for field in forbidden_pii:
            if field in selected_prefix:
                pii_findings.append({"question": card.get("name"), "field": field})

    session_properties = api.get("/api/session/properties")
    settings = {
        "report_timezone": setting_value(api, "report-timezone"),
        "public_sharing": session_properties.get("enable-public-sharing"),
        "embedding": session_properties.get("enable-embedding"),
    }
    aggregate_card_max = max((all_question_timings.get(name, 0) for name in (
        "Revenue Today", "Revenue This Month", "Visitors Today — Check-in", "Peak Check-in Hour",
        "Top Ticket Type")), default=0)

    checks = {
        "eight_dashboards": len(missing_dashboards) == 0 and len(required_dashboards) == 8,
        "all_questions_exist": len(cards) >= expected_questions,
        "all_questions_execute": not all_question_failures,
        "all_kpis_match": all(item["result"] == "PASS" for item in accuracy),
        "filters_execute_and_constrain_date": filter_pass,
        "filter_mappings_present": mapping_total > 0,
        "drill_links_present": drill_total >= 3,
        "executive_initial_load_under_5s": executive_load_seconds < 5 and executive_failures == 0,
        "aggregate_card_under_2s": aggregate_card_max < 2,
        "reader_select_allowed": select_result.returncode == 0,
        "reader_writes_denied": all(denied_writes.values()),
        "analytics_connection_uses_reader": (database_detail.get("details") or {}).get("user") == READER_USER,
        "no_mysql_connection": all(item.get("engine") != "mysql" for item in databases),
        "only_analytics_data_connection": len(databases) == 1 and analytics_database.get("engine") == "postgres",
        "no_pii_selected": not pii_findings,
        "public_sharing_disabled": settings["public_sharing"] is False,
        "embedding_disabled": settings["embedding"] is False,
        "timezone_correct": settings["report_timezone"] == "Asia/Ho_Chi_Minh",
        "permissions_graph_present": bool(analytics_permissions) and bool(collection_graph.get("groups")),
        "role_permissions_applied": data_permissions_valid and collection_permissions_valid,
    }
    properties = provision.wait_for_metabase(api)
    version = properties.get("version")
    version_tag = version.get("tag") if isinstance(version, dict) else version
    evidence = {
        "label": label,
        "verified_at_epoch": int(time.time()),
        "metabase_version": version_tag,
        "dashboards": dashboard_evidence,
        "expected_question_count": expected_questions,
        "actual_saved_question_count": len(cards),
        "accuracy": accuracy,
        "filter_test": {"question": "Revenue by Day", "date": today, "rows": len(filtered_rows), "result": filter_pass},
        "performance": {"executive_load_seconds": executive_load_seconds,
                        "executive_query_failures": executive_failures,
                        "max_aggregate_card_seconds": aggregate_card_max,
                        "max_any_card_seconds": max(all_question_timings.values(), default=0)},
        "security": {"reader_select": select_result.returncode == 0, "denied_writes": denied_writes,
                     "database_names": [item.get("name") for item in databases],
                     "database_engines": [item.get("engine") for item in databases],
                     "analytics_connection_user": (database_detail.get("details") or {}).get("user"),
                     "pii_findings": pii_findings, "settings": settings,
                     "analytics_data_permissions": analytics_permissions,
                     "collection_permissions": collection_permissions},
        "all_question_failures": all_question_failures,
        "checks": checks,
        "result": "PASS" if all(checks.values()) else "FAIL",
    }
    evidence_path.parent.mkdir(parents=True, exist_ok=True)
    evidence_path.write_text(json.dumps(evidence, indent=2, ensure_ascii=False) + "\n", encoding="utf-8")
    return evidence


def main() -> None:
    parser = argparse.ArgumentParser()
    parser.add_argument("--evidence", default="runtime-evidence/metabase-runtime-verification.json")
    parser.add_argument("--label", default="runtime")
    args = parser.parse_args()
    evidence = verify(ROOT / args.evidence, args.label)
    print(json.dumps({"label": args.label, "result": evidence["result"], "checks": evidence["checks"],
                      "executive_load_seconds": evidence["performance"]["executive_load_seconds"]}))
    if evidence["result"] != "PASS":
        raise SystemExit(1)


if __name__ == "__main__":
    main()
