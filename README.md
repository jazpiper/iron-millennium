# Iron Millennium

<p align="center">
  <img src="docs/assets/iron_millennium_cover.png" alt="Iron Millennium Cover Art" width="100%" />
</p>

> **Iron Millennium** is an on-device AI-powered grand strategy text simulation game set in the millennium era (beginning January 2000). Inspired by *Hearts of Iron*, players lead their chosen nation through military, economic, technological, diplomatic, intelligence, and domestic political challenges.

## Key Features
- **Deterministic Simulation Engine**: Core mathematical calculations (resources, economy, military strength, stability) are managed deterministically by the local engine to prevent LLM hallucination.
- **Narrative & Crisis AI GM**: Powered by 100% on-device Small Language Models (SLMs) and pre-baked historical event databases (no API cost; gameplay is fully offline after a one-time on-device model download via Google Play, see `docs/ONDEVICE_RUNTIME_SPEC.md` section 9), generating immersive historical and alternative-history events, intelligence reports, and geopolitical developments.
- **Modern Geopolitics & Tech Tree**: Starting from January 2000, navigate realistic technological advancements (precision-guided munitions, stealth, drone swarms, hypersonic weapons, AI command networks, quantum tech) and historical crises (Dot-com crash, 9/11, 2008 financial crisis, regional conflicts).

## Architecture & Roadmap
Detailed design documents and specifications are located in the `docs/` directory:
- [Game Design Document (GDD)](docs/GDD.md)
- [System Architecture](docs/ARCHITECTURE.md)
- [Data Models & Schema Contract](docs/DATA_SCHEMA.md)
- [Simulation Formulas & Mathematical Engine](docs/SIMULATION_FORMULAS.md)
- [2000s Technology Tree Specification](docs/TECH_TREE.md)
- [On-Device AI Prompt Engineering & Grammar Specification](docs/AI_PROMPT_ENGINEERING.md)
- [UI/UX Design System, Visual Tension & Audio Specification](docs/UI_UX_SPEC.md)
- [On-Device Android Runtime & NDK llama.cpp Engineering](docs/ONDEVICE_RUNTIME_SPEC.md)
- [Room SQLite Database & Persistence Specification](docs/DATABASE_SCHEMA.md)
- [Military Formations, Warfare Doctrine & Tactical Resolution](docs/MILITARY_AND_WARFARE.md)
- [2003–2009 Historical & Alternative-History Master Scenarios](docs/HISTORICAL_SCENARIOS_2003_2009.md)
- [Content Budget, Nation Scenarios & Asset Manifest](docs/CONTENT_PLAN.md)
- [Player Experience, Onboarding, Accessibility & Content Policy](docs/PLAYER_EXPERIENCE.md)
- [World AI, Deterministic NPC Geopolitics, Diplomacy & Intelligence](docs/WORLD_AI_DIPLOMACY_INTEL.md)

## Automated Balance Verification
- [Standalone Game Balance Verification Suite (`TEST_READY.md`)](TEST_READY.md): 120-turn simulation engine verifying economic, military, stability, and deterrence mechanics across 3 player archetypes. Run via `python3 scripts/verify_game_balance.py`.
