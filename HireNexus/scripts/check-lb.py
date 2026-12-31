"""Loopback-only load balancing proof, never send synthetic traffic to production."""
import argparse
import collections
import time
import urllib.request

p = argparse.ArgumentParser()
p.add_argument("--expect", type=int, choices=(1, 2), default=2)
args = p.parse_args()
# Give Caddy's active health checker time to converge after a replica starts/stops.
for attempt in range(6):
    counts = collections.Counter()
    try:
        for _ in range(12):
            with urllib.request.urlopen("http://127.0.0.1:8087/api/jobs/published", timeout=8) as response:
                assert response.status == 200
                node = response.headers.get("X-HireNexus-Upstream")
                assert node, "Missing loopback diagnostic header; check LB Caddyfile"
                counts[node] += 1
        if len(counts) == args.expect:
            print("PASS", dict(counts))
            break
    except (OSError, AssertionError) as exc:
        print(f"Waiting for LB: {type(exc).__name__}")
    time.sleep(5)
else:
    raise SystemExit(f"FAIL: expected {args.expect} upstream(s), observed {dict(counts)}")
