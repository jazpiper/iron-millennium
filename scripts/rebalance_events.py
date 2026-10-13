#!/usr/bin/env python3
"""
Crisis choice rebalancing for data/events (BALANCE_PLAN.md B2).

Run after scripts/events/build_all.py. Reports per-file and overall choice statistics, then rewrites the
choice modifiers and choice order by the fixed rules below. Narrative text, event ids and triggers are
never touched. The applied revision and the files carrying it are recorded in data/events/index.json
(`balance_revision`, `balance_files`), so a second run changes nothing and a newly added or regenerated file
(scripts/events/extended_procedural_builder.py drops its own entry) is transformed alone.
Money scale coefficients (`money_gdp_share`) are left as written; only s drives the rules.

Usage:
  python3 scripts/rebalance_events.py            # transform (no-op when already applied) and print stats
  python3 scripts/rebalance_events.py --check    # print stats only
  python3 scripts/rebalance_events.py --events-dir DIR

Rules (applied to the generated stability_delta s of each choice):
  stability_delta  = round(STAB_KEEP * max(s, 0)) - CRISIS_HIT   one-off transient; every crisis costs a little
  opinion_delta    = round(OPINION_SHARE * (s - mean of s in the event))   zero-sum within an event, so the
                     mean opinion effect stays ~0 (anything routed into opinion moves the equilibrium 10x)
  opposition_delta = hard choices (s < 0, the generated backlash) move it into the opposition stock:
                     clamp(OPP_MIN + OPP_PER_STAB_POINT * (-s - 1), OPP_MIN, OPP_MAX); otherwise 0.
                     Money and PP costs are already paid in their own currency, so they do not count as hard.
  choice order     = sorted by sha256(event_id + ":" + choice_id), so the "good" choice is not systematically first
"""

import argparse
import hashlib
import json
import math
import os
import statistics
import sys

REVISION = "b2-v1"
EVENT_FILES = [
    "events_2000_2002.json",
    "events_2003_2005.json",
    "events_2006_2008.json",
    "events_2008_2009.json",
    "events_nations_unique.json",
    "events_conditional_generic.json",
    "events_extended_procedural.json",
]
# Files covered by REVISION before index.json listed them (a `balance_revision` without `balance_files`).
LEGACY_FILES = EVENT_FILES[:6]

STAB_KEEP = 0.5
CRISIS_HIT = 2
OPINION_SHARE = 1.0
OPP_MIN = 5
OPP_MAX = 15
OPP_PER_STAB_POINT = 1


def round_half_away(x):
    return int(math.floor(abs(x) + 0.5)) * (1 if x >= 0 else -1)


def rebalance_event(event):
    choices = event["choices"]
    s_mean = statistics.mean(c["state_modifiers"].get("stability_delta", 0) for c in choices)
    for c in choices:
        mods = c["state_modifiers"]
        s = mods.get("stability_delta", 0)
        opposition = min(OPP_MAX, max(OPP_MIN, OPP_MIN + OPP_PER_STAB_POINT * (-s - 1))) if s < 0 else 0
        mods["stability_delta"] = round_half_away(STAB_KEEP * max(s, 0)) - CRISIS_HIT
        mods["opinion_delta"] = round_half_away(OPINION_SHARE * (s - s_mean))
        mods["opposition_delta"] = opposition
    choices.sort(key=lambda c: hashlib.sha256(f"{event['id']}:{c['choice_id']}".encode("utf-8")).hexdigest())


def stability_equivalent(mods):
    """Stability-months a choice is worth: stability decays 25%/mo (x4), opinion 10%/mo (x10), opposition x4 per point."""
    return (mods.get("stability_delta", 0) + 2.5 * mods.get("opinion_delta", 0)
            - mods.get("opposition_delta", 0))


def first_choice_bias(events, value):
    """Mean of the first choice minus the rest, and the share of events whose first choice is the unique best."""
    first = [value(ev["choices"][0]["state_modifiers"]) for ev in events]
    rest = [value(c["state_modifiers"]) for ev in events for c in ev["choices"][1:]]
    best_first = 0
    for ev in events:
        values = [value(c["state_modifiers"]) for c in ev["choices"]]
        if values[0] == max(values) and values.count(max(values)) == 1:
            best_first += 1
    spread = statistics.pstdev(first + rest) or 1.0
    return statistics.mean(first) - statistics.mean(rest), spread, best_first / len(events)


def stats(events):
    by_pos = {}
    all_s, all_op, all_opp = [], [], []
    for ev in events:
        for i, c in enumerate(ev["choices"]):
            mods = c["state_modifiers"]
            by_pos.setdefault(i, []).append(mods.get("stability_delta", 0))
            all_s.append(mods.get("stability_delta", 0))
            all_op.append(mods.get("opinion_delta", 0))
            all_opp.append(mods.get("opposition_delta", 0))
    bias, _, best_first = first_choice_bias(events, lambda m: m.get("stability_delta", 0))
    eq_bias, eq_sd, eq_best_first = first_choice_bias(events, stability_equivalent)
    return {
        "events": len(events),
        "stab_mean": statistics.mean(all_s),
        "stab_var": statistics.pvariance(all_s),
        "pos_mean": {i: statistics.mean(v) for i, v in sorted(by_pos.items())},
        "pos_var": {i: statistics.pvariance(v) for i, v in sorted(by_pos.items())},
        "first_bias": bias,
        "best_first_share": best_first,
        "first_positive_share": sum(1 for v in by_pos[0] if v > 0) / len(events),
        "eq_bias_sd": eq_bias / eq_sd,
        "eq_best_first_share": eq_best_first,
        "opinion_mean": statistics.mean(all_op),
        "opposition_mean": statistics.mean(all_opp),
        "opposition_share": sum(1 for v in all_opp if v != 0) / len(all_opp),
    }


def render(title, per_file):
    cols = ["events", "stab mean", "stab var", "pos0/1/2/3 mean", "pos0/1/2/3 var", "first bias",
            "best first", "first > 0", "equiv first bias (sd)", "equiv best first", "opinion mean", "opp mean",
            "opp share"]
    lines = [f"## {title}", "", "| file | " + " | ".join(cols) + " |", "|" + "---|" * (len(cols) + 1)]
    for name, st in per_file:
        pos_mean = "/".join(f"{v:+.2f}" for v in st["pos_mean"].values())
        pos_var = "/".join(f"{v:.1f}" for v in st["pos_var"].values())
        lines.append(
            f"| {name} | {st['events']} | {st['stab_mean']:+.2f} | {st['stab_var']:.2f} | {pos_mean} | {pos_var} | "
            f"{st['first_bias']:+.2f} | {st['best_first_share']:.0%} | {st['first_positive_share']:.0%} | "
            f"{st['eq_bias_sd']:+.2f} | {st['eq_best_first_share']:.0%} | "
            f"{st['opinion_mean']:+.2f} | {st['opposition_mean']:.2f} | {st['opposition_share']:.0%} |"
        )
    return "\n".join(lines)


def report(title, data):
    per_file = [(name, stats(events)) for name, events in data.items()]
    per_file.append(("ALL", stats([ev for events in data.values() for ev in events])))
    return render(title, per_file)


def main():
    parser = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    repo_root = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
    parser.add_argument("--events-dir", default=os.path.join(repo_root, "data", "events"))
    parser.add_argument("--check", action="store_true", help="print stats only, never write")
    args = parser.parse_args()

    def load(name):
        with open(os.path.join(args.events_dir, name), encoding="utf-8") as f:
            return json.load(f)

    def save(name, payload):
        with open(os.path.join(args.events_dir, name), "w", encoding="utf-8") as f:
            json.dump(payload, f, ensure_ascii=False, indent=2)

    data = {name: load(name) for name in EVENT_FILES}
    index = load("index.json")
    applied = index.get("balance_revision")
    if applied is not None and applied != REVISION:
        print(f"data/events carries revision {applied}, not {REVISION}; regenerate it with "
              "scripts/events/build_all.py first, then rerun.", file=sys.stderr)
        return 2
    done = set(index.get("balance_files", LEGACY_FILES if applied == REVISION else []))
    pending = [name for name in EVENT_FILES if name not in done]

    if args.check or not pending:
        print(report(f"Current data (revision: {applied or 'none'}, pending: {', '.join(pending) or 'none'})", data))
        if not pending and not args.check:
            print(f"\nRevision {REVISION} already applied; nothing changed.")
        return 0

    before = report("Before (pending files)", {name: data[name] for name in pending})
    for name in pending:
        for ev in data[name]:
            rebalance_event(ev)
        save(name, data[name])
    after = report(f"After ({REVISION}, all files)", data)
    index["balance_revision"] = REVISION
    index["balance_files"] = EVENT_FILES
    save("index.json", index)
    print(before)
    print()
    print(after)
    return 0


if __name__ == "__main__":
    sys.exit(main())
