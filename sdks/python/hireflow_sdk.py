"""
HireFlow Official Python SDK Foundation (v2.0.0-alpha)
Not published to PyPI without explicit release authorization.
"""
import hashlib
import hmac
import json
import time
import urllib.error
import urllib.request
from typing import Any, Dict, Iterator, Optional


class HireFlowApiError(Exception):
    def __init__(self, status: int, error_code: str, message: str, correlation_id: Optional[str] = None):
        super().__init__(f"[{status}] {error_code}: {message}")
        self.status = status
        self.error_code = error_code
        self.correlation_id = correlation_id


class HireFlowClient:
    def __init__(self, base_url: str, api_key: Optional[str] = None, access_token: Optional[str] = None, timeout: int = 10):
        self.base_url = base_url.rstrip("/")
        self.api_key = api_key
        self.access_token = access_token
        self.timeout = timeout

    def request(self, method: str, path: str, body: Optional[Dict[str, Any]] = None) -> Any:
        headers = {"Content-Type": "application/json", "Accept": "application/json"}
        if self.api_key:
            headers["X-API-Key"] = self.api_key
        if self.access_token:
            headers["Authorization"] = f"Bearer {self.access_token}"
        data = json.dumps(body).encode("utf-8") if body is not None else None
        req = urllib.request.Request(f"{self.base_url}{path}", data=data, headers=headers, method=method)
        try:
            with urllib.request.urlopen(req, timeout=self.timeout) as resp:
                parsed = json.loads(resp.read().decode("utf-8"))
                return parsed.get("data", parsed)
        except urllib.error.HTTPError as err:
            raw = err.read().decode("utf-8", errors="ignore")
            parsed = json.loads(raw) if raw.startswith("{") else {}
            raise HireFlowApiError(
                err.code,
                parsed.get("errorCode", f"HTTP_{err.code}"),
                parsed.get("message", err.reason),
                err.headers.get("X-Correlation-ID"),
            ) from err

    def paginate(self, path: str, size: int = 20) -> Iterator[list]:
        page = 0
        while True:
            sep = "&" if "?" in path else "?"
            res = self.request("GET", f"{path}{sep}page={page}&size={size}")
            items = res.get("items", [])
            if not items:
                break
            yield items
            if (page + 1) * size >= res.get("totalItems", 0):
                break
            page += 1

    @staticmethod
    def verify_webhook_signature(secret: str, header: str, raw_body: str, tolerance_seconds: int = 300) -> bool:
        parts = dict(item.strip().split("=", 1) for item in header.split(",") if "=" in item)
        ts_str = parts.get("t")
        sig = parts.get("v1")
        if not ts_str or not sig:
            return False
        ts = int(ts_str)
        if abs(int(time.time()) - ts) > tolerance_seconds:
            return False
        expected = hmac.new(secret.encode("utf-8"), f"{ts}.{raw_body}".encode("utf-8"), hashlib.sha256).hexdigest()
        return hmac.compare_digest(expected, sig)
