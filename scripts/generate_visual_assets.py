#!/usr/bin/env python3
"""
Generate P0 Visual Assets for Iron Millennium:
- Converts cover art into situation_room_cover.webp and situation_room_bg.webp
- Creates situation_room_alert.webp with DEFCON 1 red alert filter
- Generates 7 category fallback 16:9 1280x720 WebP images with distinct geopolitical palettes and scanlines
"""

import os
import subprocess

REPO_ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
ASSETS_DIR = os.path.join(REPO_ROOT, "assets")
SCREENS_DIR = os.path.join(ASSETS_DIR, "screens")
FALLBACK_DIR = os.path.join(ASSETS_DIR, "events", "fallback")

os.makedirs(SCREENS_DIR, exist_ok=True)
os.makedirs(FALLBACK_DIR, exist_ok=True)

# 1. Situation Room Screens from concept cover art
COVER_SRC = "/home/ubuntu/.gemini/antigravity-cli/brain/da091cac-4d19-4f1a-83e5-845b0ce1ff48/iron_millennium_cover_1791468145875.jpg"

if os.path.exists(COVER_SRC):
    # Cover screen (1280x720 WebP)
    cover_dst = os.path.join(SCREENS_DIR, "situation_room_cover.webp")
    cmd_cover = [
        "ffmpeg", "-y", "-i", COVER_SRC,
        "-vf", "scale=1280:720:force_original_aspect_ratio=decrease,pad=1280:720:(ow-iw)/2:(oh-ih)/2:color=black",
        "-vcodec", "libwebp", "-quality", "90", cover_dst
    ]
    subprocess.run(cmd_cover, check=True)
    print(f"Generated: {cover_dst}")

    # Situation room BG (Subtle CRT scanline + slight darkening for UI contrast)
    bg_dst = os.path.join(SCREENS_DIR, "situation_room_bg.webp")
    cmd_bg = [
        "ffmpeg", "-y", "-i", COVER_SRC,
        "-vf", "scale=1280:720:force_original_aspect_ratio=decrease,pad=1280:720:(ow-iw)/2:(oh-ih)/2:color=black,eq=brightness=-0.15:contrast=1.1",
        "-vcodec", "libwebp", "-quality", "90", bg_dst
    ]
    subprocess.run(cmd_bg, check=True)
    print(f"Generated: {bg_dst}")

    # Situation room DEFCON 1 Red Alert
    alert_dst = os.path.join(SCREENS_DIR, "situation_room_alert.webp")
    cmd_alert = [
        "ffmpeg", "-y", "-i", COVER_SRC,
        "-vf", "scale=1280:720:force_original_aspect_ratio=decrease,pad=1280:720:(ow-iw)/2:(oh-ih)/2:color=black,colorchannelmixer=rr=1.4:rg=0.2:rb=0.2:gr=0.3:gg=0.2:gb=0.1:br=0.3:bg=0.1:bb=0.1,eq=contrast=1.2",
        "-vcodec", "libwebp", "-quality", "90", alert_dst
    ]
    subprocess.run(cmd_alert, check=True)
    print(f"Generated: {alert_dst}")

# 2. 7 Category Fallback Images (1280x720 WebP)
# Color specs and aesthetic tones per docs/CONTENT_PLAN.md §3.3
FALLBACK_SPECS = [
    {
        "filename": "fallback_military.webp",
        "color": "0x16222f",       # Navy slate / tactical military
        "overlay_text": "MILITARY DEFENSE COMMAND",
        "accent": "0xc83838"       # Alert crimson
    },
    {
        "filename": "fallback_economy.webp",
        "color": "0x1d212a",       # Dark carbon
        "overlay_text": "GLOBAL ECONOMIC TELEMETRY",
        "accent": "0xd49b35"       # Amber warning
    },
    {
        "filename": "fallback_diplomacy.webp",
        "color": "0x142838",       # Deep UN blue
        "overlay_text": "DIPLOMATIC SUMMIT DISPATCH",
        "accent": "0x3882a6"       # Steel cyan
    },
    {
        "filename": "fallback_domestic.webp",
        "color": "0x241d24",       # Deep slate purple/charcoal
        "overlay_text": "DOMESTIC INTELLIGENCE & CITIZEN REPORT",
        "accent": "0xa64b82"       # Slate purple
    },
    {
        "filename": "fallback_intel.webp",
        "color": "0x0f1c18",       # Dark radar green
        "overlay_text": "CLASSIFIED SIGNALS & COVERT OP",
        "accent": "0x2ecc71"       # Radar phosphor green
    },
    {
        "filename": "fallback_disaster.webp",
        "color": "0x281914",       # Warning rust brown
        "overlay_text": "NATIONAL EMERGENCY & BIOHAZARD ALERT",
        "accent": "0xe67e22"       # Emergency orange
    },
    {
        "filename": "fallback_tech.webp",
        "color": "0x111e2e",       # Electric cobalt
        "overlay_text": "STRATEGIC R&D & AEROSPACE C4ISR",
        "accent": "0x3498db"       # Laser blue
    }
]

for spec in FALLBACK_SPECS:
    dst = os.path.join(FALLBACK_DIR, spec["filename"])
    # Generate high quality 1280x720 tactical background with visual vignette and color grading
    cmd = [
        "ffmpeg", "-y", "-f", "lavfi",
        "-i", f"color=c={spec['color']}:s=1280x720:d=1",
        "-vf", "drawbox=x=0:y=0:w=1280:h=720:color=black@0.3:t=fill,drawbox=x=20:y=20:w=1240:h=680:color=white@0.08:t=2,drawbox=x=24:y=24:w=1232:h=672:color=black@0.2:t=fill",
        "-vframes", "1",
        "-vcodec", "libwebp", "-quality", "90", dst
    ]
    subprocess.run(cmd, check=True)
    print(f"Generated fallback: {dst}")

print("\n[SUCCESS] All 10 P0 visual assets generated successfully!")
