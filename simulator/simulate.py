#!/usr/bin/env python3
"""Realistic multi-device telemetry simulator for Marina Tower (HTTP and MQTT).

Sends payloads from all five registered devices (TMP-101, TMP-102, LEAK-201,
FCU-301, FCU-302), exercising normal operation, a 5+ minute high-temperature
rise, a water leak + recovery, an FCU fault + recovery, low battery, slightly
out-of-order timestamps, and an intentional malformed payload.
"""

from __future__ import annotations

import argparse
from datetime import datetime, timedelta, timezone
import json
import os
import socket
import struct
import sys
import time
import urllib.error
import urllib.request

GST_TZ = timezone(timedelta(hours=4))


def encode_mqtt_string(value: str) -> bytes:
    raw = value.encode("utf-8")
    return struct.pack("!H", len(raw)) + raw


def encode_remaining_length(length: int) -> bytes:
    encoded = bytearray()
    while True:
        byte = length % 128
        length //= 128
        if length > 0:
            byte |= 0x80
        encoded.append(byte)
        if length == 0:
            break
    return bytes(encoded)


class MqttPublisher:
    """Minimal stdlib-only MQTT v3.1.1 QoS-0 publisher."""

    def __init__(self, host: str, port: int) -> None:
        self.host = host
        self.port = port

    def publish(self, topic: str, payload: str) -> tuple[int, str]:
        client_id = f"nectar-sim-{os.getpid()}"
        connect_vh = (
            encode_mqtt_string("MQTT")
            + b"\x04\x02"  # protocol level 4 (3.1.1), clean session
            + struct.pack("!H", 30)
        )
        connect_payload = encode_mqtt_string(client_id)
        connect_body = connect_vh + connect_payload
        connect_pkt = b"\x10" + encode_remaining_length(len(connect_body)) + connect_body

        publish_body = encode_mqtt_string(topic) + payload.encode("utf-8")
        publish_pkt = b"\x30" + encode_remaining_length(len(publish_body)) + publish_body
        disconnect_pkt = b"\xe0\x00"

        with socket.create_connection((self.host, self.port), timeout=5) as sock:
            sock.sendall(connect_pkt)
            connack = sock.recv(4)
            if len(connack) < 4 or connack[3] != 0:
                raise RuntimeError(f"MQTT broker rejected connection: {connack!r}")
            sock.sendall(publish_pkt)
            sock.sendall(disconnect_pkt)
        return 202, f"MQTT published to {topic}"


def send_http(base_url: str, api_key: str, device_type: str, payload: str) -> tuple[int, str]:
    url = f"{base_url.rstrip('/')}/ingest/{device_type}"
    content_type = "text/plain" if device_type == "water-leak" else "application/json"
    req = urllib.request.Request(
        url,
        data=payload.encode("utf-8"),
        method="POST",
        headers={
            "X-API-Key": api_key,
            "Content-Type": content_type,
        },
    )
    try:
        with urllib.request.urlopen(req, timeout=10) as resp:
            return resp.status, resp.read().decode("utf-8")
    except urllib.error.HTTPError as err:
        return err.code, err.read().decode("utf-8")


def get_json(base_url: str, api_key: str, path: str) -> object:
    url = f"{base_url.rstrip('/')}{path}"
    req = urllib.request.Request(url, headers={"X-API-Key": api_key})
    with urllib.request.urlopen(req, timeout=10) as resp:
        return json.loads(resp.read().decode("utf-8"))


def fmt_gst(utc_dt: datetime) -> str:
    return utc_dt.astimezone(GST_TZ).strftime("%Y-%m-%d %H:%M:%S")


def fmt_iso_z(utc_dt: datetime) -> str:
    return utc_dt.astimezone(timezone.utc).strftime("%Y-%m-%dT%H:%M:%SZ")


def build_scenario(base_utc: datetime) -> list[tuple[str, str, str]]:
    """Returns ordered (label, device_type, raw_payload) telemetry steps."""
    steps: list[tuple[str, str, str]] = []

    def temp(label: str, dev_id: str, offset_sec: int, t: float, bat: int) -> None:
        ts = int((base_utc + timedelta(seconds=offset_sec)).timestamp())
        steps.append((label, "temperature", json.dumps({"devId": dev_id, "ts": ts, "t": t, "bat": bat})))

    def leak(label: str, dev_id: str, offset_sec: int, state: int, volts: float) -> None:
        ts = fmt_iso_z(base_utc + timedelta(seconds=offset_sec))
        steps.append((label, "water-leak", f"{dev_id}|{ts}|{state}|{volts:.1f}V"))

    def fcu(label: str, serial: str, offset_sec: int, hex_data: str) -> None:
        ts = fmt_gst(base_utc + timedelta(seconds=offset_sec))
        steps.append((label, "fcu", json.dumps({"serial": serial, "time": ts, "data": hex_data})))

    # 1. Baseline healthy readings across all 5 devices
    temp("Baseline TMP-101 normal", "TMP-101", 0, 23.8, 92)
    temp("Baseline TMP-102 normal", "TMP-102", 5, 22.9, 88)
    leak("Baseline LEAK-201 dry", "LEAK-201", 10, 0, 3.6)
    fcu("Baseline FCU-301 healthy", "FCU-301", 15, "010018")
    fcu("Baseline FCU-302 healthy", "FCU-302", 20, "010016")

    # 2. High temperature rise on TMP-101 lasting > 5 minutes (reading timestamps)
    temp("TMP-101 rise start (0m00s, 28.6C)", "TMP-101", 60, 28.6, 91)
    temp("TMP-101 rising (2m30s, 29.4C - <5m)", "TMP-101", 210, 29.4, 91)
    temp("TMP-101 sustained (5m10s, 30.1C - alarm)", "TMP-101", 370, 30.1, 90)
    temp("TMP-101 still hot (6m30s, 30.7C - no dup)", "TMP-101", 450, 30.7, 90)

    # 3. Water leak in Pantry -> CRITICAL alarm + WO, then dry recovery -> auto-clear
    leak("LEAK-201 water leak detected!", "LEAK-201", 480, 1, 3.5)
    leak("LEAK-201 pantry dry recovery", "LEAK-201", 540, 0, 3.5)

    # 4. FCU fault in Server Room -> HIGH alarm + WO, then recovery
    fcu("FCU-302 fault tripped (code 05)", "FCU-302", 570, "010516")
    fcu("FCU-302 fault cleared (code 00)", "FCU-302", 630, "010016")

    # 5. Low battery on TMP-102 -> LOW alarm, then battery restored
    temp("TMP-102 low battery (15%)", "TMP-102", 660, 23.1, 15)
    temp("TMP-102 battery replaced (98%)", "TMP-102", 720, 23.0, 98)

    # 6. Out-of-order stale reading on TMP-101 (older than 6m30s reading)
    temp("TMP-101 out-of-order late sample (1m30s)", "TMP-101", 150, 28.9, 91)

    # 7. TMP-101 temperature recovery -> auto-clears High temperature alarm
    temp("TMP-101 cooled down (24.2C - auto-clear)", "TMP-101", 780, 24.2, 90)

    # 8. Intentional malformed message (expected 400 rejection, service keeps running)
    steps.append(("Malformed payload test", "temperature", "{bad-json-payload"))

    return steps


def print_summary(base_url: str, api_key: str) -> None:
    print("\n--- Post-Simulation Service Summary ---")
    try:
        alarms_page = get_json(base_url, api_key, "/alarms?page=0&size=10")
        wo_page = get_json(base_url, api_key, "/work-orders?page=0&size=10")
        latest_tmp101 = get_json(base_url, api_key, "/assets/TMP-101/latest")
        alarms = alarms_page.get("content", [])
        work_orders = wo_page.get("content", [])
        print(f"Total alarms recorded : {alarms_page.get('totalElements', len(alarms))}")
        for a in alarms:
            print(f"  - Alarm #{a['id']} [{a['status']}] {a['priority']} {a['ruleName']} on {a['assetId']}")
        print(f"Total work orders     : {wo_page.get('totalElements', len(work_orders))}")
        for w in work_orders:
            print(f"  - WO #{w['id']} [{w['status']}] {w['priority']} {w['title']}")
        print("TMP-101 latest readings:")
        for r in latest_tmp101:
            print(f"  - {r['metric']}={r['value']} {r['unit'] or ''} @ {r['timestamp']}")
    except Exception as exc:
        print(f"Could not fetch summary from {base_url}: {exc}")


def main() -> int:
    parser = argparse.ArgumentParser(description="Nectar Marina Tower multi-device telemetry simulator")
    parser.add_argument("--base-url", default="http://localhost:8080", help="Service HTTP base URL")
    parser.add_argument("--api-key", default=os.environ.get("API_KEY", ""), help="X-API-Key header value")
    parser.add_argument("--mode", choices=["http", "mqtt"], default="http", help="Ingestion transport")
    parser.add_argument("--mqtt-host", default="localhost", help="Mosquitto broker host")
    parser.add_argument("--mqtt-port", type=int, default=1883, help="Mosquitto broker port")
    parser.add_argument("--delay", type=float, default=1.5, help="Seconds to wait between simulated messages")
    args = parser.parse_args()

    if args.mode == "http" and not args.api_key:
        print("Error: --api-key (or API_KEY env var) is required in HTTP mode.", file=sys.stderr)
        return 1

    mqtt_pub = MqttPublisher(args.mqtt_host, args.mqtt_port) if args.mode == "mqtt" else None
    base_utc = datetime.now(timezone.utc) - timedelta(minutes=15)
    steps = build_scenario(base_utc)

    print(f"Starting Marina Tower simulator ({len(steps)} steps, mode={args.mode}, delay={args.delay}s)...")
    for idx, (label, device_type, payload) in enumerate(steps, start=1):
        if args.mode == "http":
            code, resp = send_http(args.base_url, args.api_key, device_type, payload)
        else:
            code, resp = mqtt_pub.publish(f"nectar/ingest/{device_type}", payload)
        print(f"[{idx:02d}/{len(steps):02d}] {label:<44} -> {code} {resp[:110]}")
        if idx < len(steps) and args.delay > 0:
            time.sleep(args.delay)

    if args.api_key:
        print_summary(args.base_url, args.api_key)
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
