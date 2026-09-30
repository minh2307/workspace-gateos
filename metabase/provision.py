#!/usr/bin/env python3
"""Idempotent SmartPark Metabase provisioning using only the Metabase REST API."""

from __future__ import annotations

import json
import os
import sys
import time
import urllib.error
import urllib.request
from dataclasses import dataclass, field
from pathlib import Path
from typing import Any


BASE_URL = os.environ.get("METABASE_URL", "http://metabase:3000").rstrip("/")
ADMIN_EMAIL = os.environ["METABASE_ADMIN_EMAIL"]
ADMIN_PASSWORD = os.environ["METABASE_ADMIN_PASSWORD"]
ADMIN_FIRST_NAME = os.environ.get("METABASE_ADMIN_FIRST_NAME", "SmartPark")
ADMIN_LAST_NAME = os.environ.get("METABASE_ADMIN_LAST_NAME", "Administrator")
ANALYTICS_HOST = os.environ.get("ANALYTICS_DB_HOST", "postgres-analytics")
ANALYTICS_PORT = int(os.environ.get("ANALYTICS_DB_PORT", "5432"))
ANALYTICS_DB = os.environ.get("ANALYTICS_DB_NAME", "smartpark_analytics")
ANALYTICS_SCHEMA = os.environ.get("ANALYTICS_DB_SCHEMA", "analytics")
ANALYTICS_USER = os.environ["ANALYTICS_DB_READER_USER"]
ANALYTICS_PASSWORD = os.environ["ANALYTICS_DB_READER_PASSWORD"]
EVIDENCE_PATH = Path(os.environ.get("METABASE_EVIDENCE_PATH", "/runtime-evidence/metabase-provisioning.json"))


class ApiError(RuntimeError):
    pass


class MetabaseApi:
    def __init__(self, base_url: str):
        self.base_url = base_url
        self.session_id: str | None = None

    def request(self, method: str, path: str, payload: Any | None = None) -> Any:
        data = None if payload is None else json.dumps(payload).encode("utf-8")
        headers = {"Content-Type": "application/json", "Accept": "application/json"}
        if self.session_id:
            headers["X-Metabase-Session"] = self.session_id
        request = urllib.request.Request(self.base_url + path, data=data, headers=headers, method=method)
        try:
            with urllib.request.urlopen(request, timeout=90) as response:
                body = response.read()
                if not body:
                    return None
                decoded = body.decode("utf-8")
                try:
                    return json.loads(decoded)
                except json.JSONDecodeError:
                    return decoded
        except urllib.error.HTTPError as error:
            body = error.read().decode("utf-8", errors="replace")
            raise ApiError(f"{method} {path} returned {error.code}: {body[:1500]}") from error

    def get(self, path: str) -> Any:
        return self.request("GET", path)

    def post(self, path: str, payload: Any | None = None) -> Any:
        return self.request("POST", path, payload or {})

    def put(self, path: str, payload: Any) -> Any:
        return self.request("PUT", path, payload)

    def delete(self, path: str) -> Any:
        return self.request("DELETE", path)


@dataclass
class Question:
    name: str
    display: str
    sql: str
    description: str
    filters: tuple[str, ...] = ()
    unit: str | None = None
    drill_to: str | None = None


@dataclass
class DashboardSpec:
    name: str
    collection: str
    description: str
    audience: str
    filters: tuple[str, ...]
    questions: list[Question] = field(default_factory=list)


DATE_FILTER = "[[AND d.calendar_date >= {{start_date}}]] [[AND d.calendar_date <= {{end_date}}]]"
PARK_FILTER = "[[AND p.park_name = {{park}}]]"
TICKET_FILTER = "[[AND tt.ticket_type_name = {{ticket_type}}]]"
METHOD_FILTER = "[[AND pm.method_name = {{payment_method}}]]"
SEGMENT_FILTER = "[[AND cs.segment_name = {{customer_segment}}]]"
ZONE_FILTER = "[[AND z.zone_name = {{zone}}]]"


def question(name: str, display: str, sql: str, description: str, filters=(), unit=None, drill_to=None) -> Question:
    return Question(name, display, " ".join(sql.split()), description, tuple(filters), unit, drill_to)


def dashboard_specs() -> list[DashboardSpec]:
    executive = DashboardSpec(
        "SmartPark Executive Overview", "01 Executive Overview",
        "Tổng quan điều hành: doanh thu, khách, vé, park và độ tin cậy dữ liệu.",
        "Executives, Administrators", ("start_date", "end_date", "park", "ticket_type", "payment_method"), [
            question("Revenue Today", "scalar", "SELECT COALESCE(gross_revenue,0) AS value FROM analytics.daily_revenue WHERE date_key=TO_CHAR(CURRENT_DATE,'YYYYMMDD')::int", "Doanh thu gộp hôm nay.", unit="VND", drill_to="Revenue and Payment Analytics"),
            question("Revenue This Month", "scalar", "SELECT COALESCE(SUM(dr.gross_revenue),0) AS value FROM analytics.daily_revenue dr JOIN analytics.dim_date d USING(date_key) WHERE DATE_TRUNC('month',d.calendar_date)=DATE_TRUNC('month',CURRENT_DATE)", "Doanh thu gộp tháng hiện tại.", unit="VND", drill_to="Revenue and Payment Analytics"),
            question("Total Orders Today", "scalar", "SELECT COALESCE(order_count,0) AS value FROM analytics.daily_revenue WHERE date_key=TO_CHAR(CURRENT_DATE,'YYYYMMDD')::int", "Số đơn paid hôm nay.", unit="Orders"),
            question("Successful Payments Today", "scalar", "SELECT COALESCE(payment_count,0) AS value FROM analytics.daily_revenue WHERE date_key=TO_CHAR(CURRENT_DATE,'YYYYMMDD')::int", "Thanh toán thành công hôm nay.", unit="Payments"),
            question("Average Order Value", "scalar", "SELECT average_order AS value FROM analytics.vw_analytics_kpi", "Giá trị đơn trung bình tháng.", unit="VND", drill_to="Revenue and Payment Analytics"),
            question("Tickets Sold Today", "scalar", "SELECT COALESCE(SUM(ts.tickets_sold),0) AS value FROM analytics.ticket_sales_summary ts JOIN analytics.dim_date d USING(date_key) JOIN analytics.dim_park p USING(park_key) JOIN analytics.dim_ticket_type tt USING(ticket_type_key) WHERE d.calendar_date=CURRENT_DATE " + PARK_FILTER + " " + TICKET_FILTER, "Số vé phát hành hôm nay.", ("park", "ticket_type"), "Tickets", "Ticket Sales Analytics"),
            question("Visitors Today", "scalar", "SELECT COALESCE(visitor_count,0) AS value FROM analytics.daily_visitors WHERE date_key=TO_CHAR(CURRENT_DATE,'YYYYMMDD')::int", "Lượt check-in hôm nay.", unit="Visitors", drill_to="Visitor and Check-in Analytics"),
            question("Incident Rate", "scalar", "SELECT COALESCE(incident_rate,0) AS value FROM analytics.vw_analytics_kpi", "Số incident trên 100 visitors trong tháng.", unit="Percentage", drill_to="Operations and Reliability"),
            question("Maintenance Count", "scalar", "SELECT COALESCE(maintenance_frequency,0) AS value FROM analytics.vw_analytics_kpi", "Số maintenance event trong tháng.", unit="Maintenance", drill_to="Operations and Reliability"),
            question("Analytics Freshness", "scalar", "SELECT COALESCE(ROUND(EXTRACT(EPOCH FROM (CURRENT_TIMESTAMP-MAX(processed_at)))/60.0,2),0) AS value FROM analytics.processed_analytics_event", "Số phút từ event gần nhất.", unit="Minutes"),
            question("Daily Revenue — Last 30 Days", "line", "SELECT d.calendar_date AS date, SUM(dr.gross_revenue) AS revenue_vnd FROM analytics.daily_revenue dr JOIN analytics.dim_date d USING(date_key) WHERE d.calendar_date >= CURRENT_DATE-29 " + DATE_FILTER + " GROUP BY d.calendar_date ORDER BY d.calendar_date", "Xu hướng doanh thu 30 ngày từ aggregate.", ("start_date", "end_date"), "VND"),
            question("Daily Visitors — Last 30 Days", "line", "SELECT d.calendar_date AS date, SUM(dv.visitor_count) AS visitors FROM analytics.daily_visitors dv JOIN analytics.dim_date d USING(date_key) WHERE d.calendar_date >= CURRENT_DATE-29 " + DATE_FILTER + " GROUP BY d.calendar_date ORDER BY d.calendar_date", "Xu hướng khách 30 ngày từ aggregate.", ("start_date", "end_date"), "Visitors"),
            question("Revenue by Park", "bar", "SELECT p.park_name AS park, SUM(pr.gross_revenue) AS revenue_vnd FROM analytics.park_revenue pr JOIN analytics.dim_date d USING(date_key) JOIN analytics.dim_park p USING(park_key) WHERE 1=1 " + DATE_FILTER + " " + PARK_FILTER + " GROUP BY p.park_name ORDER BY revenue_vnd DESC", "Doanh thu theo park.", ("start_date", "end_date", "park"), "VND", "Park Performance"),
            question("Tickets Sold by Ticket Type", "bar", "SELECT tt.ticket_type_name AS ticket_type, SUM(ts.tickets_sold) AS tickets FROM analytics.ticket_sales_summary ts JOIN analytics.dim_date d USING(date_key) JOIN analytics.dim_park p USING(park_key) JOIN analytics.dim_ticket_type tt USING(ticket_type_key) WHERE 1=1 " + DATE_FILTER + " " + PARK_FILTER + " " + TICKET_FILTER + " GROUP BY tt.ticket_type_name ORDER BY tickets DESC", "Loại vé phổ biến.", ("start_date", "end_date", "park", "ticket_type"), "Tickets", "Ticket Sales Analytics"),
            question("Visitors by Hour", "bar", "SELECT hour_number AS hour, SUM(visitor_count) AS visitors FROM analytics.hourly_visitors hv JOIN analytics.dim_date d USING(date_key) WHERE 1=1 " + DATE_FILTER + " GROUP BY hour_number ORDER BY hour_number", "Phân bổ khách theo giờ.", ("start_date", "end_date"), "Visitors", "Visitor and Check-in Analytics"),
            question("Payments by Method", "bar", "SELECT pm.method_name AS payment_method, COUNT(*) AS payments, SUM(fp.amount) AS revenue_vnd FROM analytics.fact_payments fp JOIN analytics.dim_date d USING(date_key) JOIN analytics.dim_payment_method pm USING(payment_method_key) JOIN analytics.dim_park p USING(park_key) WHERE 1=1 " + DATE_FILTER + " " + PARK_FILTER + " " + METHOD_FILTER + " GROUP BY pm.method_name ORDER BY payments DESC", "Thanh toán theo phương thức.", ("start_date", "end_date", "park", "payment_method"), "Payments"),
        ])

    revenue = DashboardSpec(
        "Revenue and Payment Analytics", "02 Revenue & Payments",
        "Phân tích doanh thu và thanh toán. Net revenue không trừ refund vì refund event chưa đầy đủ.",
        "Executives, Analysts", ("start_date", "end_date", "park", "payment_method"), [
            question("Gross Revenue", "scalar", "SELECT COALESCE(SUM(fdm.gross_revenue),0) AS value FROM analytics.fact_daily_metrics fdm JOIN analytics.dim_date d USING(date_key) JOIN analytics.dim_park p USING(park_key) WHERE 1=1 " + DATE_FILTER + " " + PARK_FILTER, "Gross revenue theo filter.", ("start_date", "end_date", "park"), "VND"),
            question("Order Net Revenue — Refunds Excluded", "scalar", "SELECT COALESCE(SUM(fo.net_amount),0) AS value FROM analytics.fact_orders fo JOIN analytics.dim_date d USING(date_key) JOIN analytics.dim_park p USING(park_key) WHERE 1=1 " + DATE_FILTER + " " + PARK_FILTER, "Net sau discount; chưa trừ refund.", ("start_date", "end_date", "park"), "VND"),
            question("Successful Payment Count", "scalar", "SELECT COUNT(*) AS value FROM analytics.fact_payments fp JOIN analytics.dim_date d USING(date_key) JOIN analytics.dim_park p USING(park_key) JOIN analytics.dim_payment_method pm USING(payment_method_key) WHERE 1=1 " + DATE_FILTER + " " + PARK_FILTER + " " + METHOD_FILTER, "Số payment success.", ("start_date", "end_date", "park", "payment_method"), "Payments"),
            question("Average Payment Amount", "scalar", "SELECT COALESCE(AVG(fp.amount),0) AS value FROM analytics.fact_payments fp JOIN analytics.dim_date d USING(date_key) JOIN analytics.dim_park p USING(park_key) JOIN analytics.dim_payment_method pm USING(payment_method_key) WHERE 1=1 " + DATE_FILTER + " " + PARK_FILTER + " " + METHOD_FILTER, "Giá trị payment trung bình.", ("start_date", "end_date", "park", "payment_method"), "VND"),
            question("Revenue by Day", "line", "SELECT d.calendar_date AS date,SUM(pr.gross_revenue) AS revenue_vnd FROM analytics.park_revenue pr JOIN analytics.dim_date d USING(date_key) JOIN analytics.dim_park p USING(park_key) WHERE 1=1 " + DATE_FILTER + " " + PARK_FILTER + " GROUP BY d.calendar_date ORDER BY d.calendar_date", "Revenue daily.", ("start_date", "end_date", "park"), "VND"),
            question("Revenue by Week", "bar", "SELECT DATE_TRUNC('week',d.calendar_date)::date AS week,SUM(pr.gross_revenue) AS revenue_vnd FROM analytics.park_revenue pr JOIN analytics.dim_date d USING(date_key) JOIN analytics.dim_park p USING(park_key) WHERE 1=1 " + DATE_FILTER + " " + PARK_FILTER + " GROUP BY week ORDER BY week", "Revenue weekly.", ("start_date", "end_date", "park"), "VND"),
            question("Revenue by Month", "bar", "SELECT DATE_TRUNC('month',d.calendar_date)::date AS month,SUM(pr.gross_revenue) AS revenue_vnd FROM analytics.park_revenue pr JOIN analytics.dim_date d USING(date_key) JOIN analytics.dim_park p USING(park_key) WHERE 1=1 " + DATE_FILTER + " " + PARK_FILTER + " GROUP BY month ORDER BY month", "Revenue monthly.", ("start_date", "end_date", "park"), "VND"),
            question("Revenue by Park — Payment", "bar", "SELECT p.park_name AS park,SUM(pr.gross_revenue) AS revenue_vnd FROM analytics.park_revenue pr JOIN analytics.dim_date d USING(date_key) JOIN analytics.dim_park p USING(park_key) WHERE 1=1 " + DATE_FILTER + " " + PARK_FILTER + " GROUP BY p.park_name ORDER BY revenue_vnd DESC", "Revenue by park.", ("start_date", "end_date", "park"), "VND"),
            question("Revenue by Payment Method", "bar", "SELECT pm.method_name AS payment_method,SUM(fp.amount) AS revenue_vnd FROM analytics.fact_payments fp JOIN analytics.dim_date d USING(date_key) JOIN analytics.dim_park p USING(park_key) JOIN analytics.dim_payment_method pm USING(payment_method_key) WHERE 1=1 " + DATE_FILTER + " " + PARK_FILTER + " " + METHOD_FILTER + " GROUP BY pm.method_name ORDER BY revenue_vnd DESC", "Revenue by method.", ("start_date", "end_date", "park", "payment_method"), "VND"),
            question("Order Count by Hour", "bar", "SELECT dt.hour_number AS hour,COUNT(*) AS orders FROM analytics.fact_orders fo JOIN analytics.dim_date d USING(date_key) JOIN analytics.dim_time dt USING(time_key) JOIN analytics.dim_park p USING(park_key) WHERE 1=1 " + DATE_FILTER + " " + PARK_FILTER + " GROUP BY dt.hour_number ORDER BY dt.hour_number", "Order volume by hour.", ("start_date", "end_date", "park"), "Orders"),
            question("Payment Success Trend", "line", "SELECT d.calendar_date AS date,COUNT(*) AS successful_payments FROM analytics.fact_payments fp JOIN analytics.dim_date d USING(date_key) JOIN analytics.dim_park p USING(park_key) JOIN analytics.dim_payment_method pm USING(payment_method_key) WHERE 1=1 " + DATE_FILTER + " " + PARK_FILTER + " " + METHOD_FILTER + " GROUP BY d.calendar_date ORDER BY d.calendar_date", "Successful payment trend; source fact only contains successful events.", ("start_date", "end_date", "park", "payment_method"), "Payments"),
        ])

    tickets = DashboardSpec(
        "Ticket Sales Analytics", "03 Ticket Sales", "Vé bán, doanh thu vé, price và phân khúc.",
        "Executives, Park Managers, Analysts", ("start_date", "end_date", "park", "zone", "ticket_type", "customer_segment"), [
            question("Total Tickets Sold", "scalar", "SELECT COALESCE(SUM(ts.tickets_sold),0) AS value FROM analytics.ticket_sales_summary ts JOIN analytics.dim_date d USING(date_key) JOIN analytics.dim_park p USING(park_key) JOIN analytics.dim_ticket_type tt USING(ticket_type_key) WHERE 1=1 " + DATE_FILTER + " " + PARK_FILTER + " " + TICKET_FILTER, "Tickets sold.", ("start_date", "end_date", "park", "ticket_type"), "Tickets"),
            question("Revenue from Tickets", "scalar", "SELECT COALESCE(SUM(ts.gross_revenue),0) AS value FROM analytics.ticket_sales_summary ts JOIN analytics.dim_date d USING(date_key) JOIN analytics.dim_park p USING(park_key) JOIN analytics.dim_ticket_type tt USING(ticket_type_key) WHERE 1=1 " + DATE_FILTER + " " + PARK_FILTER + " " + TICKET_FILTER, "Ticket gross revenue.", ("start_date", "end_date", "park", "ticket_type"), "VND"),
            question("Top Ticket Type", "scalar", "SELECT COALESCE((SELECT tt.ticket_type_name FROM analytics.ticket_sales_summary ts JOIN analytics.dim_date d USING(date_key) JOIN analytics.dim_park p USING(park_key) JOIN analytics.dim_ticket_type tt USING(ticket_type_key) WHERE 1=1 " + DATE_FILTER + " " + PARK_FILTER + " GROUP BY tt.ticket_type_name ORDER BY SUM(ts.tickets_sold) DESC LIMIT 1),'No data') AS value", "Top ticket type.", ("start_date", "end_date", "park")),
            question("Ticket Sales by Park", "bar", "SELECT p.park_name AS park,SUM(ts.tickets_sold) AS tickets FROM analytics.ticket_sales_summary ts JOIN analytics.dim_date d USING(date_key) JOIN analytics.dim_park p USING(park_key) JOIN analytics.dim_ticket_type tt USING(ticket_type_key) WHERE 1=1 " + DATE_FILTER + " " + PARK_FILTER + " " + TICKET_FILTER + " GROUP BY p.park_name ORDER BY tickets DESC", "Sales by park.", ("start_date", "end_date", "park", "ticket_type"), "Tickets"),
            question("Ticket Sales by Date", "line", "SELECT d.calendar_date AS date,SUM(ts.tickets_sold) AS tickets FROM analytics.ticket_sales_summary ts JOIN analytics.dim_date d USING(date_key) JOIN analytics.dim_park p USING(park_key) JOIN analytics.dim_ticket_type tt USING(ticket_type_key) WHERE 1=1 " + DATE_FILTER + " " + PARK_FILTER + " " + TICKET_FILTER + " GROUP BY d.calendar_date ORDER BY d.calendar_date", "Sales trend.", ("start_date", "end_date", "park", "ticket_type"), "Tickets"),
            question("Ticket Sales by Type", "bar", "SELECT tt.ticket_type_name AS ticket_type,SUM(ts.tickets_sold) AS tickets FROM analytics.ticket_sales_summary ts JOIN analytics.dim_date d USING(date_key) JOIN analytics.dim_park p USING(park_key) JOIN analytics.dim_ticket_type tt USING(ticket_type_key) WHERE 1=1 " + DATE_FILTER + " " + PARK_FILTER + " " + TICKET_FILTER + " GROUP BY tt.ticket_type_name ORDER BY tickets DESC", "Sales by ticket type.", ("start_date", "end_date", "park", "ticket_type"), "Tickets"),
            question("Ticket Sales by Zone", "bar", "SELECT z.zone_name AS zone,SUM(fts.quantity) AS tickets FROM analytics.fact_ticket_sales fts JOIN analytics.dim_date d USING(date_key) JOIN analytics.dim_park p USING(park_key) JOIN analytics.dim_zone z USING(zone_key) JOIN analytics.dim_ticket_type tt USING(ticket_type_key) WHERE 1=1 " + DATE_FILTER + " " + PARK_FILTER + " " + ZONE_FILTER + " " + TICKET_FILTER + " GROUP BY z.zone_name ORDER BY tickets DESC", "Sales by zone from ticket-sale grain.", ("start_date", "end_date", "park", "zone", "ticket_type"), "Tickets"),
            question("Ticket Sales by Customer Segment", "bar", "SELECT cs.segment_name AS segment,SUM(fts.quantity) AS tickets FROM analytics.fact_ticket_sales fts JOIN analytics.dim_date d USING(date_key) JOIN analytics.dim_park p USING(park_key) JOIN analytics.dim_zone z USING(zone_key) JOIN analytics.dim_ticket_type tt USING(ticket_type_key) JOIN analytics.dim_customer_segment cs USING(customer_segment_key) WHERE 1=1 " + DATE_FILTER + " " + PARK_FILTER + " " + ZONE_FILTER + " " + TICKET_FILTER + " " + SEGMENT_FILTER + " GROUP BY cs.segment_name ORDER BY tickets DESC", "Sales by non-PII segment.", ("start_date", "end_date", "park", "zone", "ticket_type", "customer_segment"), "Tickets"),
            question("Unit Price Trend", "line", "SELECT d.calendar_date AS date,AVG(fts.unit_price) AS average_unit_price_vnd FROM analytics.fact_ticket_sales fts JOIN analytics.dim_date d USING(date_key) JOIN analytics.dim_park p USING(park_key) JOIN analytics.dim_zone z USING(zone_key) JOIN analytics.dim_ticket_type tt USING(ticket_type_key) JOIN analytics.dim_customer_segment cs USING(customer_segment_key) WHERE 1=1 " + DATE_FILTER + " " + PARK_FILTER + " " + ZONE_FILTER + " " + TICKET_FILTER + " " + SEGMENT_FILTER + " GROUP BY d.calendar_date ORDER BY d.calendar_date", "Average unit price.", ("start_date", "end_date", "park", "zone", "ticket_type", "customer_segment"), "VND"),
            question("Sale Volume by Hour", "bar", "SELECT dt.hour_number AS hour,SUM(fts.quantity) AS tickets FROM analytics.fact_ticket_sales fts JOIN analytics.dim_date d USING(date_key) JOIN analytics.dim_time dt USING(time_key) JOIN analytics.dim_park p USING(park_key) JOIN analytics.dim_zone z USING(zone_key) JOIN analytics.dim_ticket_type tt USING(ticket_type_key) JOIN analytics.dim_customer_segment cs USING(customer_segment_key) WHERE 1=1 " + DATE_FILTER + " " + PARK_FILTER + " " + ZONE_FILTER + " " + TICKET_FILTER + " " + SEGMENT_FILTER + " GROUP BY dt.hour_number ORDER BY dt.hour_number", "Ticket volume by sale hour.", ("start_date", "end_date", "park", "zone", "ticket_type", "customer_segment"), "Tickets"),
        ])

    visitors = DashboardSpec(
        "Visitor and Check-in Analytics", "04 Visitor & Check-in", "Check-in volume và visitor distribution; không tính utilization khi thiếu capacity denominator.",
        "Operations, Park Managers, Analysts", ("start_date", "end_date", "park", "ticket_type"), [
            question("Visitors Today — Check-in", "scalar", "SELECT COALESCE(visitor_count,0) AS value FROM analytics.daily_visitors WHERE date_key=TO_CHAR(CURRENT_DATE,'YYYYMMDD')::int", "Visitors today.", unit="Visitors"),
            question("Visitors This Month", "scalar", "SELECT COALESCE(SUM(dv.visitor_count),0) AS value FROM analytics.daily_visitors dv JOIN analytics.dim_date d USING(date_key) WHERE DATE_TRUNC('month',d.calendar_date)=DATE_TRUNC('month',CURRENT_DATE)", "Visitors month.", unit="Visitors"),
            question("Peak Check-in Hour", "scalar", "SELECT peak_hour AS value FROM analytics.vw_analytics_kpi", "Peak hour today.", unit="Hour"),
            question("Check-ins by Date", "line", "SELECT d.calendar_date AS date,SUM(pv.visitor_count) AS visitors FROM analytics.park_visitors pv JOIN analytics.dim_date d USING(date_key) JOIN analytics.dim_park p USING(park_key) WHERE 1=1 " + DATE_FILTER + " " + PARK_FILTER + " GROUP BY d.calendar_date ORDER BY d.calendar_date", "Check-in trend.", ("start_date", "end_date", "park"), "Visitors"),
            question("Check-ins by Hour", "bar", "SELECT hour_number AS hour,SUM(visitor_count) AS visitors FROM analytics.hourly_visitors hv JOIN analytics.dim_date d USING(date_key) WHERE 1=1 " + DATE_FILTER + " GROUP BY hour_number ORDER BY hour_number", "Check-in by hour.", ("start_date", "end_date"), "Visitors"),
            question("Visitors by Park — Check-in", "bar", "SELECT p.park_name AS park,SUM(pv.visitor_count) AS visitors FROM analytics.park_visitors pv JOIN analytics.dim_date d USING(date_key) JOIN analytics.dim_park p USING(park_key) WHERE 1=1 " + DATE_FILTER + " " + PARK_FILTER + " GROUP BY p.park_name ORDER BY visitors DESC", "Visitors by park.", ("start_date", "end_date", "park"), "Visitors"),
            question("Visitors by Zone", "bar", "SELECT z.zone_name AS zone,SUM(ftu.usage_count) AS visitors FROM analytics.fact_ticket_usage ftu JOIN analytics.dim_date d USING(date_key) JOIN analytics.dim_park p USING(park_key) JOIN analytics.dim_zone z USING(zone_key) JOIN analytics.dim_ticket_type tt USING(ticket_type_key) WHERE 1=1 " + DATE_FILTER + " " + PARK_FILTER + " " + TICKET_FILTER + " GROUP BY z.zone_name ORDER BY visitors DESC", "Visitors by zone.", ("start_date", "end_date", "park", "ticket_type"), "Visitors"),
            question("Visitors by Attraction", "bar", "SELECT a.attraction_name AS attraction,SUM(ftu.usage_count) AS visitors FROM analytics.fact_ticket_usage ftu JOIN analytics.dim_date d USING(date_key) JOIN analytics.dim_park p USING(park_key) JOIN analytics.dim_attraction a USING(attraction_key) JOIN analytics.dim_ticket_type tt USING(ticket_type_key) WHERE 1=1 " + DATE_FILTER + " " + PARK_FILTER + " " + TICKET_FILTER + " GROUP BY a.attraction_name ORDER BY visitors DESC", "Visitors by attraction.", ("start_date", "end_date", "park", "ticket_type"), "Visitors"),
            question("Ticket Usage by Type", "bar", "SELECT tt.ticket_type_name AS ticket_type,SUM(ftu.usage_count) AS usages FROM analytics.fact_ticket_usage ftu JOIN analytics.dim_date d USING(date_key) JOIN analytics.dim_park p USING(park_key) JOIN analytics.dim_ticket_type tt USING(ticket_type_key) WHERE 1=1 " + DATE_FILTER + " " + PARK_FILTER + " " + TICKET_FILTER + " GROUP BY tt.ticket_type_name ORDER BY usages DESC", "Usage by ticket type.", ("start_date", "end_date", "park", "ticket_type"), "Usages"),
        ])

    parks = DashboardSpec(
        "Park Performance", "05 Park Performance", "So sánh revenue, visitor, ticket và operational load theo park.",
        "Executives, Park Managers, Operations", ("start_date", "end_date", "park"), [
            question("Park Revenue", "bar", "SELECT p.park_name AS park,SUM(fdm.gross_revenue) AS revenue_vnd FROM analytics.fact_daily_metrics fdm JOIN analytics.dim_date d USING(date_key) JOIN analytics.dim_park p USING(park_key) WHERE 1=1 " + DATE_FILTER + " " + PARK_FILTER + " GROUP BY p.park_name ORDER BY revenue_vnd DESC", "Revenue by park.", ("start_date", "end_date", "park"), "VND"),
            question("Park Visitors", "bar", "SELECT p.park_name AS park,SUM(fdm.visitor_count) AS visitors FROM analytics.fact_daily_metrics fdm JOIN analytics.dim_date d USING(date_key) JOIN analytics.dim_park p USING(park_key) WHERE 1=1 " + DATE_FILTER + " " + PARK_FILTER + " GROUP BY p.park_name ORDER BY visitors DESC", "Visitors by park.", ("start_date", "end_date", "park"), "Visitors"),
            question("Park Tickets Sold", "bar", "SELECT p.park_name AS park,SUM(fdm.tickets_sold) AS tickets FROM analytics.fact_daily_metrics fdm JOIN analytics.dim_date d USING(date_key) JOIN analytics.dim_park p USING(park_key) WHERE 1=1 " + DATE_FILTER + " " + PARK_FILTER + " GROUP BY p.park_name ORDER BY tickets DESC", "Tickets by park.", ("start_date", "end_date", "park"), "Tickets"),
            question("Average Order Value by Park", "bar", "SELECT p.park_name AS park,COALESCE(SUM(fdm.gross_revenue)/NULLIF(SUM(fdm.order_count),0),0) AS average_order_vnd FROM analytics.fact_daily_metrics fdm JOIN analytics.dim_date d USING(date_key) JOIN analytics.dim_park p USING(park_key) WHERE 1=1 " + DATE_FILTER + " " + PARK_FILTER + " GROUP BY p.park_name ORDER BY average_order_vnd DESC", "AOV by park.", ("start_date", "end_date", "park"), "VND"),
            question("Incidents by Park", "bar", "SELECT p.park_name AS park,SUM(fdm.incident_count) AS incidents FROM analytics.fact_daily_metrics fdm JOIN analytics.dim_date d USING(date_key) JOIN analytics.dim_park p USING(park_key) WHERE 1=1 " + DATE_FILTER + " " + PARK_FILTER + " GROUP BY p.park_name ORDER BY incidents DESC", "Incident count by park.", ("start_date", "end_date", "park"), "Incidents"),
            question("Maintenance by Park", "bar", "SELECT p.park_name AS park,SUM(fdm.maintenance_count) AS maintenance FROM analytics.fact_daily_metrics fdm JOIN analytics.dim_date d USING(date_key) JOIN analytics.dim_park p USING(park_key) WHERE 1=1 " + DATE_FILTER + " " + PARK_FILTER + " GROUP BY p.park_name ORDER BY maintenance DESC", "Maintenance by park.", ("start_date", "end_date", "park"), "Maintenance"),
            question("Most Popular Ticket per Park", "table", "SELECT p.park_name AS park,tt.ticket_type_name AS ticket_type,SUM(ts.tickets_sold) AS tickets FROM analytics.ticket_sales_summary ts JOIN analytics.dim_date d USING(date_key) JOIN analytics.dim_park p USING(park_key) JOIN analytics.dim_ticket_type tt USING(ticket_type_key) WHERE 1=1 " + DATE_FILTER + " " + PARK_FILTER + " GROUP BY p.park_name,tt.ticket_type_name ORDER BY p.park_name,tickets DESC", "Ticket ranking per park.", ("start_date", "end_date", "park"), "Tickets"),
            question("Peak Hour per Park", "table", "SELECT p.park_name AS park,dt.hour_number AS hour,SUM(ftu.usage_count) AS visitors FROM analytics.fact_ticket_usage ftu JOIN analytics.dim_date d USING(date_key) JOIN analytics.dim_time dt USING(time_key) JOIN analytics.dim_park p USING(park_key) WHERE 1=1 " + DATE_FILTER + " " + PARK_FILTER + " GROUP BY p.park_name,dt.hour_number ORDER BY p.park_name,visitors DESC", "Hour distribution per park.", ("start_date", "end_date", "park"), "Visitors"),
            question("Revenue versus Visitors", "bar", "SELECT p.park_name AS park,SUM(fdm.gross_revenue) AS revenue_vnd,SUM(fdm.visitor_count) AS visitors FROM analytics.fact_daily_metrics fdm JOIN analytics.dim_date d USING(date_key) JOIN analytics.dim_park p USING(park_key) WHERE 1=1 " + DATE_FILTER + " " + PARK_FILTER + " GROUP BY p.park_name ORDER BY revenue_vnd DESC", "Revenue and visitor comparison.", ("start_date", "end_date", "park")),
            question("Daily Park Metrics", "table", "SELECT d.calendar_date AS date,p.park_name AS park,fdm.order_count AS orders,fdm.gross_revenue AS revenue_vnd,fdm.tickets_sold,fdm.visitor_count AS visitors,fdm.incident_count AS incidents,fdm.maintenance_count AS maintenance FROM analytics.fact_daily_metrics fdm JOIN analytics.dim_date d USING(date_key) JOIN analytics.dim_park p USING(park_key) WHERE 1=1 " + DATE_FILTER + " " + PARK_FILTER + " ORDER BY d.calendar_date DESC,p.park_name", "Daily metrics detail.", ("start_date", "end_date", "park")),
        ])

    operations = DashboardSpec(
        "Operations and Reliability", "06 Operations", "Incident và maintenance. No data là hợp lệ khi producer chưa phát event production.",
        "Operations, Park Managers", ("start_date", "end_date", "park"), [
            question("Incident Count", "scalar", "SELECT COALESCE(SUM(fi.incident_count),0) AS value FROM analytics.fact_incidents fi JOIN analytics.dim_date d USING(date_key) JOIN analytics.dim_park p USING(park_key) WHERE 1=1 " + DATE_FILTER + " " + PARK_FILTER, "Incident count.", ("start_date", "end_date", "park"), "Incidents"),
            question("Operational Incident Rate", "scalar", "SELECT COALESCE(ROUND(100.0*SUM(fdm.incident_count)/NULLIF(SUM(fdm.visitor_count),0),4),0) AS value FROM analytics.fact_daily_metrics fdm JOIN analytics.dim_date d USING(date_key) JOIN analytics.dim_park p USING(park_key) WHERE 1=1 " + DATE_FILTER + " " + PARK_FILTER, "Incidents per 100 visitors.", ("start_date", "end_date", "park"), "Percentage"),
            question("Incidents by Severity", "bar", "SELECT fi.severity,SUM(fi.incident_count) AS incidents FROM analytics.fact_incidents fi JOIN analytics.dim_date d USING(date_key) JOIN analytics.dim_park p USING(park_key) WHERE 1=1 " + DATE_FILTER + " " + PARK_FILTER + " GROUP BY fi.severity ORDER BY incidents DESC", "Incidents by severity.", ("start_date", "end_date", "park"), "Incidents"),
            question("Operational Incidents by Park", "bar", "SELECT p.park_name AS park,SUM(fi.incident_count) AS incidents FROM analytics.fact_incidents fi JOIN analytics.dim_date d USING(date_key) JOIN analytics.dim_park p USING(park_key) WHERE 1=1 " + DATE_FILTER + " " + PARK_FILTER + " GROUP BY p.park_name ORDER BY incidents DESC", "Incidents by park.", ("start_date", "end_date", "park"), "Incidents"),
            question("Incidents by Zone", "bar", "SELECT z.zone_name AS zone,SUM(fi.incident_count) AS incidents FROM analytics.fact_incidents fi JOIN analytics.dim_date d USING(date_key) JOIN analytics.dim_park p USING(park_key) JOIN analytics.dim_zone z USING(zone_key) WHERE 1=1 " + DATE_FILTER + " " + PARK_FILTER + " GROUP BY z.zone_name ORDER BY incidents DESC", "Incidents by zone.", ("start_date", "end_date", "park"), "Incidents"),
            question("Incidents by Attraction", "bar", "SELECT a.attraction_name AS attraction,SUM(fi.incident_count) AS incidents FROM analytics.fact_incidents fi JOIN analytics.dim_date d USING(date_key) JOIN analytics.dim_park p USING(park_key) JOIN analytics.dim_attraction a USING(attraction_key) WHERE 1=1 " + DATE_FILTER + " " + PARK_FILTER + " GROUP BY a.attraction_name ORDER BY incidents DESC", "Incidents by attraction.", ("start_date", "end_date", "park"), "Incidents"),
            question("Maintenance Count — Operations", "scalar", "SELECT COALESCE(SUM(fm.maintenance_count),0) AS value FROM analytics.fact_maintenance fm JOIN analytics.dim_date d USING(date_key) JOIN analytics.dim_park p USING(park_key) WHERE 1=1 " + DATE_FILTER + " " + PARK_FILTER, "Maintenance count.", ("start_date", "end_date", "park"), "Maintenance"),
            question("Operational Maintenance by Park", "bar", "SELECT p.park_name AS park,SUM(fm.maintenance_count) AS maintenance FROM analytics.fact_maintenance fm JOIN analytics.dim_date d USING(date_key) JOIN analytics.dim_park p USING(park_key) WHERE 1=1 " + DATE_FILTER + " " + PARK_FILTER + " GROUP BY p.park_name ORDER BY maintenance DESC", "Maintenance by park.", ("start_date", "end_date", "park"), "Maintenance"),
            question("Maintenance by Attraction", "bar", "SELECT a.attraction_name AS attraction,SUM(fm.maintenance_count) AS maintenance FROM analytics.fact_maintenance fm JOIN analytics.dim_date d USING(date_key) JOIN analytics.dim_park p USING(park_key) JOIN analytics.dim_attraction a USING(attraction_key) WHERE 1=1 " + DATE_FILTER + " " + PARK_FILTER + " GROUP BY a.attraction_name ORDER BY maintenance DESC", "Maintenance by attraction.", ("start_date", "end_date", "park"), "Maintenance"),
            question("Estimated Maintenance Cost", "scalar", "SELECT COALESCE(SUM(fm.estimated_cost),0) AS value FROM analytics.fact_maintenance fm JOIN analytics.dim_date d USING(date_key) JOIN analytics.dim_park p USING(park_key) WHERE 1=1 " + DATE_FILTER + " " + PARK_FILTER, "Estimated cost.", ("start_date", "end_date", "park"), "VND"),
            question("Incident and Maintenance Trend", "line", "SELECT d.calendar_date AS date,SUM(fdm.incident_count) AS incidents,SUM(fdm.maintenance_count) AS maintenance FROM analytics.fact_daily_metrics fdm JOIN analytics.dim_date d USING(date_key) JOIN analytics.dim_park p USING(park_key) WHERE 1=1 " + DATE_FILTER + " " + PARK_FILTER + " GROUP BY d.calendar_date ORDER BY d.calendar_date", "Operational trend.", ("start_date", "end_date", "park")),
        ])

    customers = DashboardSpec(
        "Customer Analytics", "07 Customer Analytics", "Chỉ sử dụng customer segment; không hiển thị PII hoặc customer id. Segment hiện là Type 1.",
        "Executives, Analysts", ("start_date", "end_date", "park", "customer_segment"), [
            question("Orders by Customer Segment", "bar", "SELECT cs.segment_name AS segment,COUNT(*) AS orders FROM analytics.fact_orders fo JOIN analytics.dim_date d USING(date_key) JOIN analytics.dim_park p USING(park_key) JOIN analytics.dim_customer_segment cs USING(customer_segment_key) WHERE 1=1 " + DATE_FILTER + " " + PARK_FILTER + " " + SEGMENT_FILTER + " GROUP BY cs.segment_name ORDER BY orders DESC", "Orders by segment.", ("start_date", "end_date", "park", "customer_segment"), "Orders"),
            question("Revenue by Customer Segment", "bar", "SELECT cs.segment_name AS segment,SUM(fo.net_amount) AS revenue_vnd FROM analytics.fact_orders fo JOIN analytics.dim_date d USING(date_key) JOIN analytics.dim_park p USING(park_key) JOIN analytics.dim_customer_segment cs USING(customer_segment_key) WHERE 1=1 " + DATE_FILTER + " " + PARK_FILTER + " " + SEGMENT_FILTER + " GROUP BY cs.segment_name ORDER BY revenue_vnd DESC", "Revenue by segment.", ("start_date", "end_date", "park", "customer_segment"), "VND"),
            question("Tickets Sold by Customer Segment", "bar", "SELECT cs.segment_name AS segment,SUM(fts.quantity) AS tickets FROM analytics.fact_ticket_sales fts JOIN analytics.dim_date d USING(date_key) JOIN analytics.dim_park p USING(park_key) JOIN analytics.dim_customer_segment cs USING(customer_segment_key) WHERE 1=1 " + DATE_FILTER + " " + PARK_FILTER + " " + SEGMENT_FILTER + " GROUP BY cs.segment_name ORDER BY tickets DESC", "Tickets by segment.", ("start_date", "end_date", "park", "customer_segment"), "Tickets"),
            question("Visitors by Customer Segment", "bar", "SELECT cs.segment_name AS segment,SUM(ftu.usage_count) AS visitors FROM analytics.fact_ticket_usage ftu JOIN analytics.dim_date d USING(date_key) JOIN analytics.dim_park p USING(park_key) JOIN analytics.dim_customer_segment cs USING(customer_segment_key) WHERE 1=1 " + DATE_FILTER + " " + PARK_FILTER + " " + SEGMENT_FILTER + " GROUP BY cs.segment_name ORDER BY visitors DESC", "Visitors by segment.", ("start_date", "end_date", "park", "customer_segment"), "Visitors"),
            question("Average Order Value by Segment", "bar", "SELECT cs.segment_name AS segment,COALESCE(AVG(fo.net_amount),0) AS average_order_vnd FROM analytics.fact_orders fo JOIN analytics.dim_date d USING(date_key) JOIN analytics.dim_park p USING(park_key) JOIN analytics.dim_customer_segment cs USING(customer_segment_key) WHERE 1=1 " + DATE_FILTER + " " + PARK_FILTER + " " + SEGMENT_FILTER + " GROUP BY cs.segment_name ORDER BY average_order_vnd DESC", "AOV by segment.", ("start_date", "end_date", "park", "customer_segment"), "VND"),
            question("Customer Segment Distribution", "bar", "SELECT cs.segment_name AS segment,COUNT(*) AS event_orders FROM analytics.fact_orders fo JOIN analytics.dim_date d USING(date_key) JOIN analytics.dim_park p USING(park_key) JOIN analytics.dim_customer_segment cs USING(customer_segment_key) WHERE 1=1 " + DATE_FILTER + " " + PARK_FILTER + " " + SEGMENT_FILTER + " GROUP BY cs.segment_name ORDER BY event_orders DESC", "Event-order distribution, not unique persons.", ("start_date", "end_date", "park", "customer_segment"), "Orders"),
        ])

    pipeline = DashboardSpec(
        "Analytics Pipeline Health", "08 Data Quality & Pipeline", "Freshness, idempotency ledger, unknown dimensions và producer availability.",
        "Administrators, Analysts", ("start_date", "end_date"), [
            question("Processed Analytics Events", "scalar", "SELECT COUNT(*) AS value FROM analytics.processed_analytics_event", "Unique processed event count.", unit="Events"),
            question("Duplicate Fact Event IDs", "scalar", "SELECT COALESCE((SELECT SUM(c-1) FROM (SELECT event_id,COUNT(*) c FROM (SELECT event_id FROM analytics.fact_payments UNION ALL SELECT event_id FROM analytics.fact_ticket_sales UNION ALL SELECT event_id FROM analytics.fact_ticket_usage UNION ALL SELECT event_id FROM analytics.fact_incidents UNION ALL SELECT event_id FROM analytics.fact_maintenance) facts GROUP BY event_id HAVING COUNT(*)>1) duplicates),0) AS value", "Duplicate IDs across single-grain event facts; order/payment sharing is excluded intentionally.", unit="Duplicates"),
            question("Latest Event Timestamp", "scalar", "SELECT MAX(occurred_at) AS value FROM analytics.processed_analytics_event", "Latest source event timestamp."),
            question("Latest Fact Load Timestamp", "scalar", "SELECT MAX(loaded_at) AS value FROM (SELECT loaded_at FROM analytics.fact_payments UNION ALL SELECT loaded_at FROM analytics.fact_ticket_sales UNION ALL SELECT loaded_at FROM analytics.fact_ticket_usage UNION ALL SELECT loaded_at FROM analytics.fact_incidents UNION ALL SELECT loaded_at FROM analytics.fact_maintenance) facts", "Latest warehouse load timestamp."),
            question("Event-to-Fact Delay", "scalar", "SELECT COALESCE(ROUND(AVG(EXTRACT(EPOCH FROM (loaded_at-occurred_at)))::numeric,3),0) AS value FROM (SELECT loaded_at,occurred_at FROM analytics.fact_payments UNION ALL SELECT loaded_at,occurred_at FROM analytics.fact_ticket_sales UNION ALL SELECT loaded_at,occurred_at FROM analytics.fact_ticket_usage UNION ALL SELECT loaded_at,occurred_at FROM analytics.fact_incidents UNION ALL SELECT loaded_at,occurred_at FROM analytics.fact_maintenance) facts", "Average ETL delay seconds.", unit="Seconds"),
            question("Unknown Dimension Usage", "bar", "SELECT 'Park' AS dimension,COUNT(*) AS fact_rows FROM analytics.fact_daily_metrics WHERE park_key=0 UNION ALL SELECT 'Ticket Type',COUNT(*) FROM analytics.fact_ticket_sales WHERE ticket_type_key=0 UNION ALL SELECT 'Payment Method',COUNT(*) FROM analytics.fact_payments WHERE payment_method_key=0 UNION ALL SELECT 'Customer Segment',COUNT(*) FROM analytics.fact_orders WHERE customer_segment_key=0", "Unknown key usage; no PII.", unit="Rows"),
            question("Fact Rows by Event Type", "bar", "SELECT topic AS event_type,COUNT(*) AS events FROM analytics.processed_analytics_event GROUP BY topic ORDER BY events DESC", "Processed count by topic.", unit="Events"),
            question("Daily Unknown Park Count", "line", "SELECT d.calendar_date AS date,COUNT(*) AS unknown_rows FROM analytics.fact_daily_metrics fdm JOIN analytics.dim_date d USING(date_key) WHERE fdm.park_key=0 " + DATE_FILTER + " GROUP BY d.calendar_date ORDER BY d.calendar_date", "Unknown park by day.", ("start_date", "end_date"), "Rows"),
            question("Analytics Freshness — Pipeline", "scalar", "SELECT COALESCE(ROUND(EXTRACT(EPOCH FROM (CURRENT_TIMESTAMP-MAX(processed_at)))/60.0,2),0) AS value FROM analytics.processed_analytics_event", "Minutes since latest processed record.", unit="Minutes"),
            question("Operational Producer Availability", "table", "SELECT topic,COUNT(*) AS processed_events,MAX(processed_at) AS last_processed_at FROM analytics.processed_analytics_event WHERE topic IN ('incident.created','maintenance.created') GROUP BY topic ORDER BY topic", "No rows means producer has not delivered data.", unit="Events"),
        ])
    return [executive, revenue, tickets, visitors, parks, operations, customers, pipeline]


FILTER_DEFINITIONS = {
    "start_date": {"id": "start_date", "name": "From date", "slug": "start_date", "type": "date/single"},
    "end_date": {"id": "end_date", "name": "To date", "slug": "end_date", "type": "date/single"},
    "park": {"id": "park", "name": "Park", "slug": "park", "type": "category"},
    "zone": {"id": "zone", "name": "Zone", "slug": "zone", "type": "category"},
    "ticket_type": {"id": "ticket_type", "name": "Ticket type", "slug": "ticket_type", "type": "category"},
    "payment_method": {"id": "payment_method", "name": "Payment method", "slug": "payment_method", "type": "category"},
    "customer_segment": {"id": "customer_segment", "name": "Customer segment", "slug": "customer_segment", "type": "category"},
}


def template_tags(filters: tuple[str, ...]) -> dict[str, Any]:
    result = {}
    for name in filters:
        result[name] = {
            "id": name,
            "name": name,
            "display-name": FILTER_DEFINITIONS[name]["name"],
            "type": "date" if name in ("start_date", "end_date") else "text",
            "required": False,
        }
    return result


def visualization_settings(question_spec: Question) -> dict[str, Any]:
    settings: dict[str, Any] = {
        "graph.show_values": True,
        "graph.show_goal": False,
        "table.pivot_column": "end",
    }
    if question_spec.unit == "VND":
        settings["column_settings"] = {
            '["name","value"]': {"number_style": "currency", "currency": "VND", "currency_style": "code"},
            '["name","revenue_vnd"]': {"number_style": "currency", "currency": "VND", "currency_style": "code"},
            '["name","average_order_vnd"]': {"number_style": "currency", "currency": "VND", "currency_style": "code"},
            '["name","average_unit_price_vnd"]': {"number_style": "currency", "currency": "VND", "currency_style": "code"},
        }
    if question_spec.unit == "Percentage":
        settings.setdefault("column_settings", {})['["name","value"]'] = {"number_style": "percent", "scale": 0.01, "decimals": 2}
    return settings


def wait_for_metabase(api: MetabaseApi) -> dict[str, Any]:
    for _ in range(90):
        try:
            health = api.get("/api/health")
            if health.get("status") == "ok":
                return api.get("/api/session/properties")
        except Exception:
            pass
        time.sleep(2)
    raise RuntimeError("Metabase did not become healthy")


def setup_and_login(api: MetabaseApi, properties: dict[str, Any]) -> None:
    setup_token = properties.get("setup-token")
    if setup_token:
        api.post("/api/setup", {
            "token": setup_token,
            "user": {"first_name": ADMIN_FIRST_NAME, "last_name": ADMIN_LAST_NAME,
                     "email": ADMIN_EMAIL, "password": ADMIN_PASSWORD},
            "prefs": {"site_name": "SmartPark BI", "site_locale": "en", "allow_tracking": False},
        })
    session = api.post("/api/session", {"username": ADMIN_EMAIL, "password": ADMIN_PASSWORD})
    api.session_id = session["id"]
    for setting, value in (("report-timezone", "Asia/Ho_Chi_Minh"),
                           ("enable-public-sharing", False), ("enable-embedding", False),
                           ("anon-tracking-enabled", False),
                           ("custom-formatting", {"date_style": "DD/MM/YYYY", "time_style": "HH:mm"})):
        try:
            api.put(f"/api/setting/{setting}", {"value": value})
        except ApiError:
            # Environment variables already enforce these security settings.
            pass


def list_items(value: Any) -> list[dict[str, Any]]:
    if isinstance(value, list):
        return value
    if isinstance(value, dict):
        for key in ("data", "items"):
            if isinstance(value.get(key), list):
                return value[key]
    return []


def ensure_database(api: MetabaseApi) -> int:
    databases = list_items(api.get("/api/database"))
    for database in databases:
        if database.get("is_sample") or database.get("name") == "Sample Database":
            api.delete(f"/api/database/{int(database['id'])}")
    databases = list_items(api.get("/api/database"))
    existing = next((database for database in databases if database.get("name") == "SmartPark Analytics"), None)
    payload = {
        "engine": "postgres", "name": "SmartPark Analytics",
        "details": {"host": ANALYTICS_HOST, "port": ANALYTICS_PORT, "dbname": ANALYTICS_DB,
                    "user": ANALYTICS_USER, "password": ANALYTICS_PASSWORD, "ssl": False,
                    "schema-filters-type": "inclusion", "schema-filters-patterns": ANALYTICS_SCHEMA},
        "is_full_sync": True, "is_on_demand": False,
        "schedules": {"metadata_sync": {"schedule_day": None, "schedule_frame": None,
                                          "schedule_hour": 3, "schedule_type": "daily"},
                      "cache_field_values": {"schedule_day": None, "schedule_frame": None,
                                               "schedule_hour": 4, "schedule_type": "daily"}},
    }
    if existing:
        database_id = int(existing["id"])
        api.put(f"/api/database/{database_id}", payload)
    else:
        database_id = int(api.post("/api/database", payload)["id"])
    api.post(f"/api/database/{database_id}/sync_schema")
    for _ in range(60):
        metadata = api.get(f"/api/database/{database_id}/metadata?include_hidden=true")
        analytics_tables = [table for table in metadata.get("tables", []) if table.get("schema") == ANALYTICS_SCHEMA]
        if len(analytics_tables) >= 20:
            return database_id
        time.sleep(2)
    raise RuntimeError("Analytics schema sync did not expose expected tables")


def ensure_collections(api: MetabaseApi) -> dict[str, int]:
    all_collections = list_items(api.get("/api/collection?tree=true&exclude-archived=true"))
    root = next((item for item in all_collections if item.get("name") == "SmartPark BI"), None)
    if not root:
        root = api.post("/api/collection", {"name": "SmartPark BI", "description": "Curated SmartPark BI dashboards", "color": "#2563EB"})
    result = {"SmartPark BI": int(root["id"])}
    child_names = [
        "01 Executive Overview", "02 Revenue & Payments", "03 Ticket Sales", "04 Visitor & Check-in",
        "05 Park Performance", "06 Operations", "07 Customer Analytics", "08 Data Quality & Pipeline",
    ]
    all_collections = list_items(api.get("/api/collection?tree=true&exclude-archived=true"))
    for index, name in enumerate(child_names):
        existing = next((item for item in all_collections
                         if item.get("name") == name and item.get("parent_id") == root["id"]), None)
        if not existing:
            existing = api.post("/api/collection", {"name": name, "parent_id": root["id"],
                                                       "color": ["#2563EB", "#0F766E", "#7C3AED", "#0891B2",
                                                                 "#CA8A04", "#DC2626", "#9333EA", "#475569"][index]})
        result[name] = int(existing["id"])
    return result


def ensure_groups(api: MetabaseApi) -> dict[str, int]:
    groups = {group["name"]: int(group["id"]) for group in list_items(api.get("/api/permissions/group"))}
    for name in ("Executives", "Park Managers", "Operations", "Analysts"):
        if name not in groups:
            created = api.post("/api/permissions/group", {"name": name})
            groups[name] = int(created["id"])
    return groups


def ensure_dashboards(api: MetabaseApi, specs: list[DashboardSpec], collections: dict[str, int]) -> dict[str, int]:
    existing = list_items(api.get("/api/dashboard"))
    result = {}
    for spec in specs:
        dashboard = next((item for item in existing if item.get("name") == spec.name), None)
        parameters = [FILTER_DEFINITIONS[name] for name in spec.filters]
        payload = {"name": spec.name, "description": spec.description,
                   "collection_id": collections[spec.collection], "parameters": parameters}
        if dashboard:
            dashboard_id = int(dashboard["id"])
            api.put(f"/api/dashboard/{dashboard_id}", payload)
        else:
            dashboard_id = int(api.post("/api/dashboard", payload)["id"])
        result[spec.name] = dashboard_id
    return result


def ensure_card(api: MetabaseApi, database_id: int, collection_id: int, spec: Question,
                existing_cards: list[dict[str, Any]]) -> int:
    payload = {
        "name": spec.name, "description": spec.description, "display": spec.display,
        "collection_id": collection_id, "visualization_settings": visualization_settings(spec),
        "dataset_query": {"database": database_id, "type": "native",
                          "native": {"query": spec.sql, "template-tags": template_tags(spec.filters)}},
    }
    existing = next((card for card in existing_cards
                     if card.get("name") == spec.name and card.get("collection_id") == collection_id), None)
    if existing:
        card_id = int(existing["id"])
        api.put(f"/api/card/{card_id}", payload)
        return card_id
    created = api.post("/api/card", payload)
    card_id = int(created["id"])
    existing_cards.append(created)
    return card_id


def add_cards_to_dashboard(api: MetabaseApi, dashboard_id: int, dashboard_spec: DashboardSpec,
                           card_ids: list[tuple[Question, int]], dashboards: dict[str, int]) -> int:
    current = api.get(f"/api/dashboard/{dashboard_id}")
    existing_by_card_id = {dashcard.get("card_id"): dashcard for dashcard in current.get("dashcards", [])}
    dashcards: list[dict[str, Any]] = []
    scalar_count = sum(spec.display == "scalar" for spec, _ in card_ids)
    for index, (spec, card_id) in enumerate(card_ids):
        mappings = [{"parameter_id": tag, "card_id": card_id,
                     "target": ["variable", ["template-tag", tag]]} for tag in spec.filters]
        existing = existing_by_card_id.get(card_id)
        body: dict[str, Any] = {
            "id": int(existing["id"]) if existing else -(index + 1),
            "card_id": card_id,
            "parameter_mappings": mappings,
        }
        row = (index // 6) * 3 if spec.display == "scalar" else 6 + ((index - scalar_count) // 2) * 6
        if spec.display == "scalar":
            body.update({"row": row, "col": (index % 6) * 4, "size_x": 4, "size_y": 3})
        else:
            chart_index = index - scalar_count
            body.update({"row": max(6, row), "col": (chart_index % 2) * 12, "size_x": 12, "size_y": 6})
        if spec.drill_to:
            body["visualization_settings"] = {"click_behavior": {"type": "link", "linkType": "dashboard",
                                                                    "targetId": dashboards[spec.drill_to],
                                                                    "parameterMapping": {}}}
        dashcards.append(body)
    api.put(f"/api/dashboard/{dashboard_id}", {"dashcards": dashcards, "tabs": current.get("tabs", [])})
    return sum(card_id not in existing_by_card_id for _, card_id in card_ids)


def apply_data_permissions(api: MetabaseApi, groups: dict[str, int], database_id: int) -> bool:
    graph = api.get("/api/permissions/graph")
    graph_groups = graph.setdefault("groups", {})
    all_users_id = groups.get("All Users")
    if all_users_id:
        graph_groups.setdefault(str(all_users_id), {})[str(database_id)] = {
            "view-data": "unrestricted", "create-queries": "no"}
    for name in ("Executives", "Park Managers", "Operations"):
        graph_groups.setdefault(str(groups[name]), {})[str(database_id)] = {
            "view-data": "unrestricted", "create-queries": "no"}
    graph_groups.setdefault(str(groups["Analysts"]), {})[str(database_id)] = {
        "view-data": "unrestricted", "create-queries": "query-builder-and-native"}
    api.put("/api/permissions/graph", graph)
    return True


def apply_collection_permissions(api: MetabaseApi, groups: dict[str, int],
                                 collections: dict[str, int]) -> bool:
    graph = api.get("/api/collection/graph")
    graph_groups = graph.setdefault("groups", {})
    root_id = str(collections["SmartPark BI"])
    child_ids = {name: str(collection_id) for name, collection_id in collections.items()
                 if name != "SmartPark BI"}
    access = {
        "Executives": {"01 Executive Overview", "02 Revenue & Payments", "03 Ticket Sales",
                       "05 Park Performance", "07 Customer Analytics"},
        "Park Managers": {"03 Ticket Sales", "04 Visitor & Check-in", "05 Park Performance",
                          "06 Operations"},
        "Operations": {"04 Visitor & Check-in", "05 Park Performance", "06 Operations",
                       "08 Data Quality & Pipeline"},
        "Analysts": set(child_ids),
    }
    if groups.get("All Users"):
        permissions = graph_groups.setdefault(str(groups["All Users"]), {})
        permissions[root_id] = "none"
        permissions.update({collection_id: "none" for collection_id in child_ids.values()})
    for group_name, allowed_collections in access.items():
        permissions = graph_groups.setdefault(str(groups[group_name]), {})
        granted_level = "write" if group_name == "Analysts" else "read"
        permissions[root_id] = granted_level
        permissions.update({collection_id: (granted_level if name in allowed_collections else "none")
                            for name, collection_id in child_ids.items()})
    if groups.get("Administrators"):
        permissions = graph_groups.setdefault(str(groups["Administrators"]), {})
        permissions[root_id] = "write"
        permissions.update({collection_id: "write" for collection_id in child_ids.values()})
    api.put("/api/collection/graph", graph)
    return True


def validate_cards(api: MetabaseApi, card_ids: dict[str, int]) -> tuple[dict[str, Any], dict[str, float]]:
    names = ["Revenue Today", "Revenue This Month", "Average Order Value", "Visitors Today — Check-in",
             "Peak Check-in Hour", "Top Ticket Type", "Incident Rate", "Maintenance Count"]
    values: dict[str, Any] = {}
    timings: dict[str, float] = {}
    for name in names:
        started = time.monotonic()
        result = api.post(f"/api/card/{card_ids[name]}/query")
        timings[name] = round(time.monotonic() - started, 4)
        rows = result.get("data", {}).get("rows", [])
        values[name] = rows[0][0] if rows and rows[0] else None
    return values, timings


def main() -> None:
    api = MetabaseApi(BASE_URL)
    properties = wait_for_metabase(api)
    setup_and_login(api, properties)
    database_id = ensure_database(api)
    collections = ensure_collections(api)
    groups = ensure_groups(api)
    specs = dashboard_specs()
    dashboards = ensure_dashboards(api, specs, collections)
    existing_cards = list_items(api.get("/api/card?f=all"))
    all_card_ids: dict[str, int] = {}
    dashboard_card_counts: dict[str, int] = {}
    created_mappings = 0
    for dashboard_spec in specs:
        cards: list[tuple[Question, int]] = []
        for card_spec in dashboard_spec.questions:
            card_id = ensure_card(api, database_id, collections[dashboard_spec.collection], card_spec, existing_cards)
            all_card_ids[card_spec.name] = card_id
            cards.append((card_spec, card_id))
        created_mappings += add_cards_to_dashboard(api, dashboards[dashboard_spec.name], dashboard_spec, cards, dashboards)
        dashboard_card_counts[dashboard_spec.name] = len(cards)
    data_permissions_applied = apply_data_permissions(api, groups, database_id)
    collection_permissions_applied = apply_collection_permissions(api, groups, collections)
    kpi_values, query_timings = validate_cards(api, all_card_ids)

    dashboard_runtime = {}
    total_parameter_mappings = 0
    total_drill_links = 0
    for name, dashboard_id in dashboards.items():
        detail = api.get(f"/api/dashboard/{dashboard_id}")
        mappings = sum(len(card.get("parameter_mappings", [])) for card in detail.get("dashcards", []))
        drill_links = sum(1 for card in detail.get("dashcards", [])
                          if card.get("visualization_settings", {}).get("click_behavior", {}).get("type") == "link")
        total_parameter_mappings += mappings
        total_drill_links += drill_links
        dashboard_runtime[name] = {"id": dashboard_id, "cards": len(detail.get("dashcards", [])),
                                   "filters": len(detail.get("parameters", [])),
                                   "parameter_mappings": mappings, "drill_links": drill_links}

    sanitized_database = api.get(f"/api/database/{database_id}")
    evidence = {
        "metabase_version": properties.get("version", {}).get("tag") or properties.get("version-info", {}).get("tag"),
        "database": {"id": database_id, "name": sanitized_database.get("name"),
                     "engine": sanitized_database.get("engine"), "analytics_user": ANALYTICS_USER,
                     "schema": ANALYTICS_SCHEMA},
        "collections": collections,
        "groups": groups,
        "dashboards": dashboard_runtime,
        "dashboard_count": len(dashboards), "question_count": len(all_card_ids),
        "parameter_mapping_count": total_parameter_mappings,
        "drill_link_count": total_drill_links,
        "permissions_applied": {
            "data": data_permissions_applied,
            "collections": collection_permissions_applied,
        },
        "kpi_values": kpi_values, "query_timings_seconds": query_timings,
        "max_kpi_query_seconds": max(query_timings.values()),
        "provisioned_at_epoch": int(time.time()),
    }
    EVIDENCE_PATH.parent.mkdir(parents=True, exist_ok=True)
    EVIDENCE_PATH.write_text(json.dumps(evidence, indent=2, ensure_ascii=False) + "\n", encoding="utf-8")
    print(json.dumps({"status": "ok", "dashboards": len(dashboards), "questions": len(all_card_ids),
                      "parameter_mappings": total_parameter_mappings, "drill_links": total_drill_links,
                      "max_kpi_query_seconds": evidence["max_kpi_query_seconds"]}))


if __name__ == "__main__":
    try:
        main()
    except Exception as error:
        print(f"Provisioning failed: {error}", file=sys.stderr)
        raise
