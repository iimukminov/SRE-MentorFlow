import argparse
import json
import time
import urllib.request
from datetime import datetime


def main():
    parser = argparse.ArgumentParser(description="Traffic generator for Envoy Gateway strategies")
    parser.add_argument("--url", default="http://localhost:8888/api/v1/version", help="Target URL")
    parser.add_argument("--rate", type=float, default=0.25, help="Interval between requests in seconds")
    parser.add_argument("--count", type=int, default=0, help="Number of requests (0 = infinite)")
    parser.add_argument("--header", action="append", default=[], help="Extra header in 'Key: Value' format")
    parser.add_argument("--log", default="", help="Optional path to save output log file")
    args = parser.parse_args()

    headers = {}
    for h in args.header:
        if ":" in h:
            k, v = h.split(":", 1)
            headers[k.strip()] = v.strip()

    log_file = open(args.log, "w", encoding="utf-8") if args.log else None

    def emit(line: str):
        print(line, flush=True)
        if log_file:
            log_file.write(line + "\n")
            log_file.flush()

    stats = {}
    errors = 0
    total = 0

    emit(f"Target: {args.url} | Interval: {args.rate}s | Headers: {headers}")
    emit("-" * 85)

    try:
        while True:
            ts = datetime.now().strftime("%H:%M:%S")
            req = urllib.request.Request(args.url, headers=headers)
            try:
                with urllib.request.urlopen(req, timeout=2.0) as resp:
                    raw = resp.read().decode("utf-8")
                    data = json.loads(raw)
                    ver = data.get("version", "unknown")
                    pod = data.get("pod", "unknown")
                    grp = data.get("userGroup", "default")
                    hdr_ver = resp.headers.get("X-App-Version", "-")
                    stats[ver] = stats.get(ver, 0) + 1
                    total += 1
                    emit(f"{ts} | HTTP {resp.status} | Version: {ver} (Hdr: {hdr_ver}) | Pod: {pod} | Group: {grp}")
            except Exception as e:
                errors += 1
                total += 1
                emit(f"{ts} | ERROR  | {e}")

            if args.count > 0 and total >= args.count:
                break
            time.sleep(args.rate)
    except KeyboardInterrupt:
        pass
    finally:
        emit("-" * 85)
        summary_parts = [f"{k}: {v} ({(v / total * 100):.1f}%)" for k, v in sorted(stats.items())] if total else []
        emit(f"SUMMARY | Total: {total} | Errors: {errors} | " + " | ".join(summary_parts))
        if log_file:
            log_file.close()


if __name__ == "__main__":
    main()