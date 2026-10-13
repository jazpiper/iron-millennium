#!/usr/bin/env python3
"""
Master Event Dataset Builder & Validator for Iron Millennium.
Assembles, validates, and writes the 180 campaign events and the extended-reign procedural templates into data/events/.
"""

import os
import sys
import json

# Add script directory to sys.path
SCRIPT_DIR = os.path.dirname(os.path.abspath(__file__))
if SCRIPT_DIR not in sys.path:
    sys.path.insert(0, SCRIPT_DIR)

from act1_builder import get_act1_events
from act2_builder import get_act2_events
from act3_builder import get_act3_events
from act4_builder import get_act4_events
from nations_unique_builder import get_nations_unique_part1
from nations_unique_builder_part2 import get_nations_unique_part2
from nations_unique_builder_part3 import get_nations_unique_part3
from nations_unique_builder_part4 import get_nations_unique_part4
from conditional_generic_builder_part1 import get_conditional_generic_part1
from conditional_generic_builder_part2 import get_conditional_generic_part2
from extended_procedural_builder import get_extended_procedural

VALID_FALLBACK_KEYS = {
    "fallback_military",
    "fallback_economy",
    "fallback_diplomacy",
    "fallback_domestic",
    "fallback_intel",
    "fallback_disaster",
    "fallback_tech"
}

VALID_CATEGORIES = {
    "군사", "외교", "경제", "정치", "첩보", "사회", "기술"
}

def validate_event(event, index, source_name):
    prefix = f"[{source_name} #{index} id={event.get('id', 'MISSING')}]"
    
    # Required keys
    required_keys = ["id", "title", "description", "category", "trigger", "choices", "image_asset_path", "image_fallback_key", "sfx_cue"]
    for k in required_keys:
        if k not in event:
            raise ValueError(f"{prefix} Missing required field: {k}")
            
    # Field types & content
    if not isinstance(event["id"], str) or not event["id"].strip():
        raise ValueError(f"{prefix} 'id' must be non-empty string")
    if not isinstance(event["title"], str) or not event["title"].strip():
        raise ValueError(f"{prefix} 'title' must be non-empty string")
    if not isinstance(event["description"], str) or not event["description"].strip():
        raise ValueError(f"{prefix} 'description' must be non-empty string")
    if event["category"] not in VALID_CATEGORIES:
        raise ValueError(f"{prefix} Invalid category '{event['category']}', expected one of {VALID_CATEGORIES}")
    if not isinstance(event["trigger"], dict):
        raise ValueError(f"{prefix} 'trigger' must be a dict")
        
    # Choices
    choices = event["choices"]
    if not isinstance(choices, list) or len(choices) < 3 or len(choices) > 4:
        raise ValueError(f"{prefix} 'choices' must be a list of 3 or 4 choices (got {len(choices)})")
        
    choice_ids = set()
    for c_idx, c in enumerate(choices):
        c_prefix = f"{prefix} choice #{c_idx}"
        for ck in ["choice_id", "label", "expected_impact", "state_modifiers"]:
            if ck not in c:
                raise ValueError(f"{c_prefix} Missing choice field: {ck}")
        if c["choice_id"] in choice_ids:
            raise ValueError(f"{c_prefix} Duplicate choice_id '{c['choice_id']}' in event")
        choice_ids.add(c["choice_id"])
        if not isinstance(c["state_modifiers"], dict):
            raise ValueError(f"{c_prefix} 'state_modifiers' must be a dict")

    # Image fallback key
    if event["image_fallback_key"] not in VALID_FALLBACK_KEYS:
        raise ValueError(f"{prefix} Invalid image_fallback_key '{event['image_fallback_key']}', expected one of {VALID_FALLBACK_KEYS}")

    # SFX cue
    if not isinstance(event["sfx_cue"], str) or not event["sfx_cue"].strip():
        raise ValueError(f"{prefix} 'sfx_cue' must be non-empty string")

def main():
    print("=== Iron Millennium Master Event Dataset Builder ===")
    
    # 1. Historical Events (Act 1 ~ 4)
    act1 = get_act1_events()
    act2 = get_act2_events()
    act3 = get_act3_events()
    act4 = get_act4_events()
    
    print(f"Act 1 (2000-2002): {len(act1)} events")
    print(f"Act 2 (2003-2005): {len(act2)} events")
    print(f"Act 3 (2006-2008.08): {len(act3)} events")
    print(f"Act 4 (2008.09-2009): {len(act4)} events")
    total_historical = len(act1) + len(act2) + len(act3) + len(act4)
    print(f"Total Historical Events: {total_historical} (Expected: 60)")
    assert total_historical == 60, f"Expected 60 historical events, got {total_historical}"

    # 2. Nation Unique Events
    nat1 = get_nations_unique_part1()
    nat2 = get_nations_unique_part2()
    nat3 = get_nations_unique_part3()
    nat4 = get_nations_unique_part4()
    nations_all = nat1 + nat2 + nat3 + nat4
    print(f"Nation Unique Events: {len(nations_all)} (Expected: 60)")
    assert len(nations_all) == 60, f"Expected 60 nation unique events, got {len(nations_all)}"

    # 3. Conditional Generic Events
    gen1 = get_conditional_generic_part1()
    gen2 = get_conditional_generic_part2()
    generic_all = gen1 + gen2
    print(f"Conditional Generic Events: {len(generic_all)} (Expected: 60)")
    assert len(generic_all) == 60, f"Expected 60 generic events, got {len(generic_all)}"

    # Grand Total
    grand_total = total_historical + len(nations_all) + len(generic_all)
    print(f"\nGrand Total Events: {grand_total} (Expected: 180)")
    assert grand_total == 180, f"Expected 180 events total, got {grand_total}"

    # 4. Extended-reign procedural templates (outside the 180 campaign events)
    procedural_all = get_extended_procedural()
    print(f"Extended Procedural Templates: {len(procedural_all)}")
    grand_total += len(procedural_all)

    # Schema & Uniqueness Validation
    all_events_grouped = [
        ("Act 1", act1),
        ("Act 2", act2),
        ("Act 3", act3),
        ("Act 4", act4),
        ("Nation Unique", nations_all),
        ("Conditional Generic", generic_all),
        ("Extended Procedural", procedural_all)
    ]
    
    seen_ids = set()
    master_index = []
    
    for group_name, ev_list in all_events_grouped:
        for idx, ev in enumerate(ev_list):
            validate_event(ev, idx, group_name)
            eid = ev["id"]
            if eid in seen_ids:
                raise ValueError(f"Duplicate global event ID found: '{eid}' in {group_name}")
            seen_ids.add(eid)
            master_index.append({
                "id": ev["id"],
                "title": ev["title"],
                "category": ev["category"],
                "trigger": ev["trigger"],
                "image_fallback_key": ev["image_fallback_key"],
                "choices_count": len(ev["choices"])
            })
            
    print(f"All {len(seen_ids)} event IDs are verified strictly unique and schema-compliant!")

    # Write JSON Files
    repo_root = os.path.dirname(os.path.dirname(SCRIPT_DIR))
    output_dir = os.path.join(repo_root, "data", "events")
    os.makedirs(output_dir, exist_ok=True)

    files_to_write = [
        ("events_2000_2002.json", act1),
        ("events_2003_2005.json", act2),
        ("events_2006_2008.json", act3),
        ("events_2008_2009.json", act4),
        ("events_nations_unique.json", nations_all),
        ("events_conditional_generic.json", generic_all),
        ("events_extended_procedural.json", procedural_all),
        ("index.json", {
            "total_events": grand_total,
            "counts": {
                "historical_act1": len(act1),
                "historical_act2": len(act2),
                "historical_act3": len(act3),
                "historical_act4": len(act4),
                "historical_total": total_historical,
                "nations_unique": len(nations_all),
                "conditional_generic": len(generic_all),
                "extended_procedural": len(procedural_all)
            },
            "events": master_index
        })
    ]

    for fname, data in files_to_write:
        fpath = os.path.join(output_dir, fname)
        with open(fpath, "w", encoding="utf-8") as f:
            json.dump(data, f, ensure_ascii=False, indent=2)
        print(f"Successfully wrote {fname} ({len(data) if isinstance(data, list) else data['total_events']} records)")

    print(f"\n[SUCCESS] Master Event Dataset build complete: 180 campaign events + {len(procedural_all)} extended templates validated and written!")

if __name__ == "__main__":
    main()
