#!/usr/bin/env python3
"""Deterministic Gemini generateContent mock for local HTTP E2E. No request body is logged."""
import json
import os
import time
from datetime import date, timedelta
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer

MODE = os.getenv("GEMINI_MOCK_MODE", "valid")
COUNTS = {"requests": 0}


class Handler(BaseHTTPRequestHandler):
    def log_message(self, fmt, *args):
        print("gemini-mock", self.command, self.path, flush=True)

    def send_json(self, status, payload):
        body = json.dumps(payload).encode()
        self.send_response(status)
        self.send_header("Content-Type", "application/json")
        self.send_header("Content-Length", str(len(body)))
        self.send_header("Connection", "close")
        self.end_headers()
        self.wfile.write(body)
        self.wfile.flush()
        self.close_connection = True

    def do_GET(self):
        if self.path == "/health":
            return self.send_json(200, {"status": "UP", "mode": MODE})
        if self.path == "/metrics":
            return self.send_json(200, COUNTS)
        return self.send_json(404, {"error": "not found"})

    def do_POST(self):
        COUNTS["requests"] += 1
        raw = self.read_request_body()
        if MODE == "rate-limit":
            return self.send_json(429, {"error": {"status": "RESOURCE_EXHAUSTED"}})
        if MODE == "timeout":
            time.sleep(float(os.getenv("GEMINI_MOCK_TIMEOUT_SECONDS", "35")))
        if MODE == "invalid-json":
            output = "{not-valid-json"
        else:
            try:
                request = json.loads(raw)
                text = request["contents"][0]["parts"][0]["text"]
                if "feature JSON: " in text:
                    marker = "feature JSON: "
                    features = json.loads(text[text.index(marker) + len(marker):])
                    output = json.dumps(build_output(features))
                elif "TRUSTED_CONTEXT_JSON:" in text:
                    output = json.dumps(build_chat_output(text))
                else:
                    raise ValueError("unsupported deterministic request")
            except Exception:
                return self.send_json(400, {"error": {"status": "INVALID_ARGUMENT"}})
        return self.send_json(200, {
            "candidates": [{"content": {"parts": [{"text": output}]}}],
            "usageMetadata": {"promptTokenCount": 24, "candidatesTokenCount": 18},
        })

    def read_request_body(self):
        length = self.headers.get("Content-Length")
        if length:
            return self.rfile.read(min(int(length), 2_000_000))
        if self.headers.get("Transfer-Encoding", "").lower() == "chunked":
            chunks = bytearray()
            while len(chunks) < 2_000_000:
                size_line = self.rfile.readline().split(b";", 1)[0].strip()
                if not size_line:
                    break
                size = int(size_line, 16)
                if size == 0:
                    self.rfile.readline()
                    break
                chunks.extend(self.rfile.read(size))
                self.rfile.read(2)
            return bytes(chunks)
        return b""


def build_output(features):
    forecast_type = features["forecastType"]
    summary = features["summary"]
    start = date.fromisoformat(features["forecastFrom"])
    end = date.fromisoformat(features["forecastTo"])
    metric = {
        "REVENUE_DAILY": "averageRevenue",
        "TICKET_DEMAND": "averageTickets",
    }.get(forecast_type, "averageVisitors")
    base = max(0.0, float(summary.get(metric, 0)))
    if forecast_type == "PEAK_HOUR":
        base = max(0, float(summary.get("dominantPeakHour") or 12))
    trend = max(.8, min(1.2, 1 + float(summary.get("trendPercent", 0)) / 100))
    predictions = []
    current = start
    while current <= end:
        weekend = current.weekday() >= 5
        expected = base * trend * (1.12 if weekend and forecast_type != "PEAK_HOUR" else 1)
        hour = int(summary.get("dominantPeakHour") or 15)
        predictions.append({
            "date": current.isoformat(),
            "expectedValue": round(expected, 4),
            "lowerBound": round(expected * .88, 4),
            "upperBound": round(expected * 1.12, 4),
            "confidence": .78,
            "peakHours": [f"{hour:02d}:00-{min(23, hour + 2):02d}:00"],
            "riskLevel": "MEDIUM" if weekend else "LOW",
        })
        current += timedelta(days=1)
    return {
        "forecastType": forecast_type,
        "parkId": features["parkId"],
        "predictions": predictions,
        "summary": "Deterministic local Gemini mock forecast for decision support.",
        "recommendations": ["Review staffing and capacity manually before operational changes."],
    }


def build_chat_output(prompt):
    marker = "ALLOWED_SOURCE_IDS: "
    source_line = prompt[prompt.rfind(marker) + len(marker):].splitlines()[0].strip()
    allowed = json.loads(source_line)
    citations = allowed[:1]
    answer = (
        "Dữ liệu SmartPark đã được truy vấn qua ngữ cảnh chỉ-đọc. "
        "Vui lòng đối chiếu nguồn trích dẫn trước khi ra quyết định vận hành."
        if citations else
        "Không có đủ dữ liệu được xác minh để trả lời câu hỏi này."
    )
    return {"answer": answer, "grounded": bool(citations), "citations": citations}


if __name__ == "__main__":
    ThreadingHTTPServer(("0.0.0.0", 8090), Handler).serve_forever()
