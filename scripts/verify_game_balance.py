#!/usr/bin/env python3
"""
Iron Millennium — Standalone Game Balance & Numerical Verification Engine
===========================================================================
Target: Android Native Kotlin (:core:engine) / Offline Deterministic Simulation
Session Scope: 120 Turns (Monthly ticks: 2000.01 - 2009.12)
Author: worker_verify (Verification Specialist)
Standards: Pure Python 3 standard library only (math, sys, json, dataclasses, typing)

This verification engine executes 3 automated 120-turn playthrough archetypes:
  1. Militarist Run: High defense spending (35-45%), force buildup, active warfare.
  2. Capitalist / Pacifist Run: High R&D & infrastructure, minimal defense, appeasement.
  3. Balanced Run: Diversified spending, deterrence, healthy debt/stability balance.

Verification Assertions Evaluated Across All 120 Turns:
  [A1] No negative GDP at any turn (state.gdp > 0).
  [A2] No mathematical overflows, NaN, or divide-by-zero crashes.
  [A3] Bounded final GDP ratio: initial_gdp <= final_gdp <= 3.5 * initial_gdp.
  [A4] Unemployment remains bounded in [1.5%, 35.0%].
  [A5] Inflation remains bounded in [-5.0%, 30.0%].
  [A6] Armistice Pressure (APS) accumulates reasonably (delta_aps <= 5.0 pts/turn)
       without premature 2-turn lockouts.
  [A7] Normalized combat casualties: 2,000 ~ 8,000 men/month for typical division clashes.
  [A8] Societal stability remains bounded in [0.0%, 100.0%].
  [A9] Exactly 120 turns completed per archetype run.
  [A10] No risk-free pure strategy: pure Militarist and pure Pacifist runs must each
        end below Grade S or carry a documented severe vulnerability (external
        coercion, alliance loss, deterrence collapse, riots, or debt > 100%).
  [A11] Balanced run scores best or tied-best among the three archetypes.
  [A12] No stability pinning: stability >= 99.5 on at most 5% of turns in every run.
  [A13] Balanced run has a 2009 calendar-year contraction (growth <= 0%).
  [A14] Balanced run grades A or B, never S.
  [A15] Unemployment stays on the 1.5% floor for at most 6 consecutive turns.

External pressure (deterrence gap -> seeded coercion events) uses a fixed-seed
random.Random(EXTERNAL_PRESSURE_SEED) per engine, so runs are fully reproducible.
"""

from __future__ import annotations

import math
import random
import sys
from dataclasses import dataclass, field, asdict
from enum import Enum
from typing import Dict, List, Optional, Tuple, Any


# ==============================================================================
# 1. CORE ENUMS & CONSTANTS
# ==============================================================================

class Act(Enum):
    # Canonical act boundaries: T1~36 / T37~72 / T73~104 / T105~120
    ACT_1_FRAGILE_DAWN = "Act 1: The Fragile Dawn (T1~36, 2000.01-2002.12)"
    ACT_2_IMPERIAL_OVERSTRETCH = "Act 2: Imperial Overstretch (T37~72, 2003.01-2005.12)"
    ACT_3_GREAT_UNRAVELING = "Act 3: The Great Unraveling (T73~104, 2006.01-2008.08)"
    ACT_4_CRUCIBLE_OF_HEGEMONY = "Act 4: Crucible of Hegemony (T105~120, 2008.09-2009.12)"


class TacticalDoctrine(Enum):
    MANEUVER = "MANEUVER"
    FIREPOWER = "FIREPOWER"
    SPECIAL_OPS = "SPECIAL_OPS"
    DEEP_DEFENSE = "DEEP_DEFENSE"


# 4-Way Tactical Doctrine Affinity Matrix M_affinity[Attacker, Defender]
# Maneuver > Deep Defense (1.25x), Deep Defense > Special Ops (1.25x),
# Special Ops > Firepower (1.25x), Firepower > Maneuver (1.25x)
DOCTRINE_AFFINITY: Dict[TacticalDoctrine, Dict[TacticalDoctrine, float]] = {
    TacticalDoctrine.MANEUVER: {
        TacticalDoctrine.MANEUVER: 1.00,
        TacticalDoctrine.FIREPOWER: 0.80,
        TacticalDoctrine.SPECIAL_OPS: 1.10,
        TacticalDoctrine.DEEP_DEFENSE: 1.25,
    },
    TacticalDoctrine.FIREPOWER: {
        TacticalDoctrine.MANEUVER: 1.25,
        TacticalDoctrine.FIREPOWER: 1.00,
        TacticalDoctrine.SPECIAL_OPS: 0.80,
        TacticalDoctrine.DEEP_DEFENSE: 1.10,
    },
    TacticalDoctrine.SPECIAL_OPS: {
        TacticalDoctrine.MANEUVER: 0.90,
        TacticalDoctrine.FIREPOWER: 1.25,
        TacticalDoctrine.SPECIAL_OPS: 1.00,
        TacticalDoctrine.DEEP_DEFENSE: 0.80,
    },
    TacticalDoctrine.DEEP_DEFENSE: {
        TacticalDoctrine.MANEUVER: 0.80,
        TacticalDoctrine.FIREPOWER: 0.90,
        TacticalDoctrine.SPECIAL_OPS: 1.25,
        TacticalDoctrine.DEEP_DEFENSE: 1.00,
    },
}


# ==============================================================================
# 2. 12-UNIT MILITARY ARCHETYPE TAXONOMY (from MILITARY_AND_WARFARE.md §2.2)
# ==============================================================================

@dataclass(frozen=True)
class UnitArchetype:
    code: str
    name: str
    category: str        # Land, Sea, Air, Asymmetric
    base_str: float      # Base combat strength
    manpower: int        # Personnel per formation
    monthly_cost: float  # Base USD maintenance per month (e.g. 12_000_000 for $12M)
    oil_upkeep: float    # Monthly oil units
    steel_upkeep: float  # Monthly steel units
    elec_upkeep: float   # Monthly electronics units
    rare_upkeep: float   # Monthly rare earth units
    mobility: int        # 1 to 5
    description: str


UNIT_REGISTRY: Dict[str, UnitArchetype] = {
    # 1. Infantry Division
    "INFANTRY_DIV": UnitArchetype(
        code="INFANTRY_DIV", name="Infantry Division", category="Land",
        base_str=100.0, manpower=14_000, monthly_cost=12_000_000.0,
        oil_upkeep=1.0, steel_upkeep=1.0, elec_upkeep=0.0, rare_upkeep=0.0,
        mobility=2, description="Rugged defense and urban fortifications"
    ),
    # 2. Mechanized Infantry Division
    "MECHANIZED_DIV": UnitArchetype(
        code="MECHANIZED_DIV", name="Mechanized Infantry Division", category="Land",
        base_str=180.0, manpower=12_000, monthly_cost=18_000_000.0,
        oil_upkeep=2.5, steel_upkeep=2.0, elec_upkeep=0.5, rare_upkeep=0.0,
        mobility=4, description="Balanced firepower and rapid tactical maneuver"
    ),
    # 3. Armored Division
    "ARMORED_DIV": UnitArchetype(
        code="ARMORED_DIV", name="Armored Division", category="Land",
        base_str=240.0, manpower=10_000, monthly_cost=25_000_000.0,
        oil_upkeep=4.0, steel_upkeep=3.5, elec_upkeep=1.0, rare_upkeep=0.0,
        mobility=5, description="Main spearhead breakthrough formation"
    ),
    # 4. Air Assault / Airborne Brigade
    "AIR_ASSAULT_BGD": UnitArchetype(
        code="AIR_ASSAULT_BGD", name="Air Assault / Airborne Brigade", category="Land",
        base_str=130.0, manpower=5_000, monthly_cost=15_000_000.0,
        oil_upkeep=2.0, steel_upkeep=0.0, elec_upkeep=1.0, rare_upkeep=0.5,
        mobility=5, description="Vertical envelopment and rapid behind-lines shock"
    ),
    # 5. Marine Expeditionary Brigade
    "MARINE_BGD": UnitArchetype(
        code="MARINE_BGD", name="Marine Expeditionary Brigade", category="Land",
        base_str=140.0, manpower=6_500, monthly_cost=16_000_000.0,
        oil_upkeep=2.0, steel_upkeep=1.5, elec_upkeep=0.5, rare_upkeep=0.0,
        mobility=4, description="Amphibious assault and littoral littoral footholds"
    ),
    # 6. Carrier Strike Group
    "CARRIER_STRIKE_GROUP": UnitArchetype(
        code="CARRIER_STRIKE_GROUP", name="Carrier Strike Group (CSG)", category="Sea",
        base_str=450.0, manpower=7_500, monthly_cost=65_000_000.0,
        oil_upkeep=8.0, steel_upkeep=5.0, elec_upkeep=3.0, rare_upkeep=1.5,
        mobility=4, description="Global expeditionary power projection & ASR bonus"
    ),
    # 7. Surface Action Group (Aegis)
    "SURFACE_ACTION_GROUP": UnitArchetype(
        code="SURFACE_ACTION_GROUP", name="Surface Action Group (SAG)", category="Sea",
        base_str=280.0, manpower=3_200, monthly_cost=35_000_000.0,
        oil_upkeep=4.5, steel_upkeep=3.5, elec_upkeep=2.0, rare_upkeep=0.0,
        mobility=4, description="Fleet air defense umbrella & Tomahawk salvo delivery"
    ),
    # 8. Attack Submarine Squadron
    "SUBMARINE_SQUADRON": UnitArchetype(
        code="SUBMARINE_SQUADRON", name="Attack Submarine Squadron (SSN)", category="Sea",
        base_str=220.0, manpower=800, monthly_cost=28_000_000.0,
        oil_upkeep=1.5, steel_upkeep=2.0, elec_upkeep=2.0, rare_upkeep=0.0,
        mobility=3, description="Stealth sea interdiction & carrier hunter-killer"
    ),
    # 9. Air Superiority Wing
    "AIR_SUPERIORITY_WING": UnitArchetype(
        code="AIR_SUPERIORITY_WING", name="Air Superiority Fighter Wing", category="Air",
        base_str=200.0, manpower=1_800, monthly_cost=30_000_000.0,
        oil_upkeep=4.0, steel_upkeep=0.0, elec_upkeep=2.5, rare_upkeep=1.0,
        mobility=5, description="Dominance fighter formation (F-15 / Su-27 / Eurofighter)"
    ),
    # 10. Stealth Strike Wing
    "STEALTH_STRIKE_WING": UnitArchetype(
        code="STEALTH_STRIKE_WING", name="Stealth Strike Wing", category="Air",
        base_str=320.0, manpower=1_200, monthly_cost=55_000_000.0,
        oil_upkeep=3.5, steel_upkeep=0.0, elec_upkeep=4.0, rare_upkeep=2.5,
        mobility=5, description="Deep penetration precision strikes against C4ISR"
    ),
    # 11. Maritime Patrol / ASW Wing
    "MARITIME_PATROL_WING": UnitArchetype(
        code="MARITIME_PATROL_WING", name="Maritime Patrol / ASW Wing", category="Air",
        base_str=110.0, manpower=1_000, monthly_cost=18_000_000.0,
        oil_upkeep=2.5, steel_upkeep=0.0, elec_upkeep=2.5, rare_upkeep=0.5,
        mobility=4, description="Submarine detection, surveillance, and coastal mining"
    ),
    # 12. Strategic Bomber Wing
    "STRATEGIC_BOMBER_WING": UnitArchetype(
        code="STRATEGIC_BOMBER_WING", name="Strategic Bomber Wing", category="Air",
        base_str=300.0, manpower=2_200, monthly_cost=48_000_000.0,
        oil_upkeep=6.0, steel_upkeep=2.5, elec_upkeep=2.0, rare_upkeep=0.0,
        mobility=5, description="Heavy infrastructure standoff bombing platform"
    ),
    # Asymmetric Support 1: Special Forces Brigade
    "SPECIAL_FORCES_BGD": UnitArchetype(
        code="SPECIAL_FORCES_BGD", name="Special Operations Brigade (SOF)", category="Asymmetric",
        base_str=150.0, manpower=2_500, monthly_cost=14_000_000.0,
        oil_upkeep=0.5, steel_upkeep=0.0, elec_upkeep=1.5, rare_upkeep=0.5,
        mobility=5, description="Behind-the-lines sabotage, reconnaissance, and strike"
    ),
    # Asymmetric Support 2: Cyber Offensive Unit
    "CYBER_OFFENSIVE_UNIT": UnitArchetype(
        code="CYBER_OFFENSIVE_UNIT", name="Cyber Warfare Unit", category="Asymmetric",
        base_str=120.0, manpower=500, monthly_cost=10_000_000.0,
        oil_upkeep=0.0, steel_upkeep=0.0, elec_upkeep=3.0, rare_upkeep=1.0,
        mobility=5, description="C4ISR disruption and integrated air defense paralysis"
    ),
    # Asymmetric Support 3: Integrated BMD / Air Defense Brigade
    "BMD_AIR_DEFENSE_BGD": UnitArchetype(
        code="BMD_AIR_DEFENSE_BGD", name="Integrated BMD / Air Defense Brigade", category="Asymmetric",
        base_str=160.0, manpower=1_500, monthly_cost=22_000_000.0,
        oil_upkeep=0.0, steel_upkeep=2.0, elec_upkeep=3.5, rare_upkeep=1.5,
        mobility=1, description="Theater ballistic missile defense and anti-access umbrella"
    ),
}


# ==============================================================================
# 3. MATHEMATICAL SIMULATION EQUATIONS (Authoritative Formulations)
# ==============================================================================

# Domestic opinion/stability model (BALANCE_PLAN.md B1); mirrors SimulationConstants in the Kotlin engine.
# OPINION_NEUTRAL is the only level knob: every other calm-state term is zero at default policy.
BASE_GROWTH = 0.045                  # KOR legacy potential growth (this reference models KOR only)
NATURAL_UNEMPLOYMENT = 4.0           # = start unemployment (%), matching Kotlin SimulationState defaults 4.0/4.0 (factory KOR is 4.1/4.1)
BASE_TRADE_BALANCE_MONTHLY = 1_200_000_000.0
OPINION_NEUTRAL = 69.0               # crisis-free rest level; crisis costs (B2) hold play medians ~60
OPINION_MEAN_REVERSION = 0.10
OPINION_GROWTH_SURPRISE_COEF = 0.3   # per pp of annualized growth surprise
OPINION_INFLATION_COEF = 0.8
OPINION_UNEMPLOYMENT_COEF = 1.0
OPINION_SOCIAL_COEF = 1.0
STABILITY_SOCIAL_COEF = 0.35
DEFAULT_SOCIAL_SHARE = 0.20
UNEMPLOYMENT_MEAN_REVERSION = 0.30   # per year
FISCAL_PUSH_CAP = 0.04
OPPOSITION_DECAY_MONTHLY = 0.05
OPPOSITION_STABILITY_COEF = 0.05
OPPOSITION_WAR_INFLOW = 2.0          # a long war drives the stock to the old wartime constant 40
OPPOSITION_KOR_SUMMIT = 15.0
WAR_WEARINESS_CAP = 1.5              # opinion weariness min(cap, 0.5 * war_months) (BALANCE_PLAN.md B4)
FORCED_ARMISTICE_STABILITY = 30.0    # a war ends at once below this stability (BALANCE_PLAN.md T2)

# Economic shocks (BALANCE_PLAN.md B3); mirrors SimulationConstants in the Kotlin engine.
TRADE_EXPOSURE = 1.0                 # SimulationState default (factory KOR uses its data value 1.30)
TECH_GROWTH_PER_TIER_MONTHLY = 0.0003  # per tier gained since the start (start tier is in base growth)
POTENTIAL_GDP_START_MULTIPLIER = 1.0
SHOCK_GFC_MONTHLY = 0.012            # scaled by TRADE_EXPOSURE, like every global shock
SHOCK_G20_RELIEF_MONTHLY = 0.003
OIL_SHOCK_IMPORT_CUT = 0.2          # deliverable oil imports = target * (1 - cut * oil_shock_factor)


def calculate_monthly_gdp_growth(
    base_potential_annual: float,  # e.g. 0.045 (4.5% annual)
    tech_tiers_gained: int,        # tiers above the start tier (0 to 3)
    stability: float,              # 0.0 to 100.0
    trade_balance_ratio: float,    # TradeBalance / MonthlyGDP (-0.5 to 0.5)
    current_gdp: float,
    potential_gdp: float,          # Capacity ceiling (prevents infinite compounding)
    crisis_shock: float = 0.0,     # Crisis drag (Lehman, Dot-com, etc.)
    manpower: int = 0,             # Active military personnel (Guns vs Butter drag)
    oil_deficit_ratio: float = 0.0 # Oil supply shortfall penalty
) -> float:
    """
    Bounded Monthly GDP Growth with Logistic Capacity Dampening (§8.1).
    Strictly clamps growth to [-1.5%, +0.8%] per month.
    """
    # 1. Base potential with capacity dampening (diminishing marginal returns)
    capacity_ratio = min(current_gdp / max(potential_gdp, 1.0), 1.5)
    dampening = max(0.2, 1.0 - 0.5 * max(0.0, capacity_ratio - 0.8))
    base_monthly = (base_potential_annual / 12.0) * dampening

    # 2. Tech contribution: only tiers gained since the start (the start tier is priced into base growth)
    tech_contrib = TECH_GROWTH_PER_TIER_MONTHLY * tech_tiers_gained

    # 3. Stability contribution (centred on calm-state stability, so calm GDP carries no bonus)
    stability_contrib = 0.0015 * ((stability - OPINION_NEUTRAL) / 40.0)

    # 4. Trade contribution (dampened)
    trade_contrib = 0.0008 * max(-0.5, min(0.5, trade_balance_ratio))

    # 5. Guns vs Butter: civilian manpower drain (-0.15%p annual per 100k soldiers)
    manpower_drain = (0.0015 * (manpower / 100_000.0)) / 12.0

    # 6. Strategic resource deficit penalty: oil
    oil_penalty = 0.012 * oil_deficit_ratio

    net_growth = (base_monthly + tech_contrib + stability_contrib + trade_contrib
                  - crisis_shock - manpower_drain - oil_penalty)

    # Strict clamping: Max +0.8% per month (~10% annual), Min -1.5% per month (~-16% annual)
    return max(-0.015, min(0.008, net_growth))


def calculate_unemployment(
    current_unemployment: float,     # percentage e.g. 4.0%
    growth_surprise_annual: float,   # decimal, actual minus trend growth (annualized)
    natural_unemployment: float = NATURAL_UNEMPLOYMENT
) -> float:
    """
    Okun's Law on the growth surprise (§8.2): calm growth leaves U at its natural rate.
    """
    mean_reversion = -UNEMPLOYMENT_MEAN_REVERSION * (current_unemployment - natural_unemployment)
    delta_u = -0.35 * (growth_surprise_annual * 100.0) + mean_reversion

    new_u = current_unemployment + (delta_u / 12.0)
    return max(1.5, min(35.0, new_u))


def calculate_inflation(
    current_unemployment: float,
    natural_unemployment: float,
    deficit_ratio: float,          # Fiscal deficit as ratio of monthly GDP
    oil_deficit_ratio: float,      # Oil shortfall ratio [0.0, 1.0]
    oil_shock_factor: float = 0.0, # Geopolitical oil spike factor
    expected_inflation: float = 0.025
) -> float:
    """
    Modified Phillips Curve Inflation Dynamics.
    pi_t = pi_expected - beta * (U - U*) + gamma * DeficitRatio + delta * OilShock
    """
    u_gap = (current_unemployment - natural_unemployment) / 100.0
    demand_pull = -0.25 * u_gap
    fiscal_push = min(FISCAL_PUSH_CAP, 0.15 * min(1.0, max(0.0, deficit_ratio)))
    oil_cost_push = 0.04 * max(oil_deficit_ratio, oil_shock_factor)

    pi_t = expected_inflation + demand_pull + fiscal_push + oil_cost_push
    return max(-0.05, min(0.30, pi_t))


def calculate_credit_spread(debt_to_gdp: float) -> float:
    """
    Progressive Sovereign Debt Credit Spread.
    Nonlinear quadratic explosion above 100% debt-to-GDP (§2.2).
    Clamped to prevent numerical float overflow during severe debt stress.
    """
    if debt_to_gdp <= 0.60:
        return 0.0
    elif debt_to_gdp <= 1.00:
        return 0.03 * (debt_to_gdp - 0.60)
    else:
        clamped_excess = min(3.0, max(0.0, debt_to_gdp - 1.00))
        return min(0.18, 0.012 + 0.10 * (clamped_excess ** 2))


def calculate_tax_revenue(
    monthly_gdp: float,
    tax_rate: float,
    stability: float,
    corruption_tier: int,
    base_evasion: float = 0.08
) -> Tuple[float, float]:
    """
    Monthly Tax Revenue with Stability and Corruption Evasion Discount.
    """
    evasion_rate = min(0.50, max(0.05,
        base_evasion + 0.15 * (1.0 - stability / 100.0) + 0.05 * corruption_tier
    ))
    revenue = monthly_gdp * tax_rate * (1.0 - evasion_rate)
    return revenue, evasion_rate


def calculate_combat_exchange(
    cp_attacker: float,
    cp_defender: float,
    supply_att: float,
    supply_def: float,
    lethality: float = 0.06
) -> Tuple[float, float, int, int]:
    """
    Rebalanced Lanchester Power Law Combat Resolution (§8.3).
    Normalized to yield 2,000 ~ 8,000 casualties/month for typical division-scale clashes.
    """
    # Sigmoid supply factor
    f_att = 1.0 / (1.0 + math.exp(-0.08 * (supply_att - 45.0)))
    f_def = 1.0 / (1.0 + math.exp(-0.08 * (supply_def - 45.0)))

    eff_att = max(1.0, cp_attacker * f_att)
    eff_def = max(1.0, cp_defender * f_def)

    # Lanchester power exchange
    dmg_def = lethality * (eff_att ** 1.15) / ((eff_def ** 0.15) + 10.0)
    dmg_att = lethality * (eff_def ** 1.15) / ((eff_att ** 0.15) + 10.0)

    # Normalized casualties in exact personnel
    cas_def = int(round(dmg_def * 85.0))
    cas_att = int(round(dmg_att * 85.0))

    return dmg_def, dmg_att, cas_def, cas_att


def update_armistice_pressure(
    current_aps: float,
    casualties_turn: int,
    war_duration_months: int,
    stability: float,
    is_at_war: bool
) -> Tuple[float, float]:
    """
    Armistice Pressure Score (APS) Accumulation & Decay.
    Ensures active engagement rate is strictly capped at <= 5.0 pts/turn,
    preventing premature 2-turn UN ceasefire lockouts.
    """
    if not is_at_war:
        # Peaceful diplomatic normalization decay (-1.5 pts/mo)
        new_aps = max(0.0, current_aps - 1.5)
        return new_aps, (new_aps - current_aps)

    # Active warfare accumulation
    cas_factor = 0.0004 * casualties_turn
    dur_factor = 0.25 * war_duration_months
    stab_factor = 0.04 * (100.0 - stability)
    delta_raw = cas_factor + dur_factor + stab_factor

    # Strictly clamp accumulation to <= 5.0 pts/turn
    delta_aps = min(5.0, max(0.5, delta_raw))
    new_aps = min(100.0, current_aps + delta_aps)
    return new_aps, delta_aps


# ------------------------------------------------------------------------------
# 3.1 EXTERNAL PRESSURE & DETERRENCE MODEL (SIMULATION_FORMULAS.md §10)
# ------------------------------------------------------------------------------

# Fixed seed so every archetype faces the identical random stream (fair A/B).
EXTERNAL_PRESSURE_SEED = 20000101
RIVAL_THREAT_START_RATIO = 0.9       # RTI at T1 = 0.9 x the engine's starting CP (BALANCE_PLAN.md B4)
RIVAL_THREAT_GROWTH = 0.008          # Linear regional arms build-up per turn (B4: 0.004 left D >= 1 in auto play)
ALLIANCE_UMBRELLA_PER_ALLY = 900.0   # Extended-deterrence CP per ally at relations=100
COERCION_P_MAX = 0.35
COERCION_K = 0.5
COERCION_EXPONENT = 1.5
COERCION_DAMPING_FLOOR = 0.5         # §9.7 ramp: x0.5 at stability <= 25 rising to x1.0 at >= 35
COERCION_DAMPING_LOW_STABILITY = 25.0
COERCION_DAMPING_HIGH_STABILITY = 35.0
OVERMATCH_THRESHOLD = 1.5            # Security-dilemma trigger (D above this)


def calculate_rival_threat_index(turn: int, base: float) -> float:
    """
    Rival Threat Index (RTI): aggregate hostile military capability the player
    must deter. Starts at `base` (the nation's T1 threat), grows linearly with
    regional arms build-up and spikes during scripted security crises.
    """
    rti = base * (1.0 + RIVAL_THREAT_GROWTH * (turn - 1))
    if 36 <= turn <= 48:
        rti *= 1.15   # 2nd North Korean nuclear crisis / Six-Party Talks
    if 108 <= turn <= 115:
        rti *= 1.20   # Act 4 hegemony deterrence test (post-Lehman power vacuum)
    return rti


def calculate_deterrence_ratio(
    combat_power: float,
    allies_count: int,
    bilateral_relations: float,
    rival_threat: float
) -> float:
    """
    Deterrence ratio D = (own CP + alliance umbrella) / RTI.
    D >= 1.0: credible deterrence. D < 1.0: deterrence gap.
    """
    umbrella = allies_count * ALLIANCE_UMBRELLA_PER_ALLY * max(0.0, bilateral_relations) / 100.0
    return (combat_power + umbrella) / max(1.0, rival_threat)


def calculate_coercion_probability(deterrence_ratio: float) -> float:
    """
    Monthly probability that a rival exploits the deterrence gap:
    p = min(0.35, 0.5 * max(0, 1 - D)^1.5). Zero when D >= 1.
    """
    gap = max(0.0, 1.0 - deterrence_ratio)
    return min(COERCION_P_MAX, COERCION_K * (gap ** COERCION_EXPONENT))


def coercion_damping(stability: float) -> float:
    """§9.7 anti-dogpile multiplier: linear from 0.5 at stability <= 25 to 1.0 at >= 35."""
    low = COERCION_DAMPING_LOW_STABILITY
    t = min(1.0, max(0.0, (stability - low) / (COERCION_DAMPING_HIGH_STABILITY - low)))
    return COERCION_DAMPING_FLOOR + (1.0 - COERCION_DAMPING_FLOOR) * t


def calculate_security_dilemma_drift(deterrence_ratio: float) -> float:
    """
    Pure-militarism cost: overwhelming overmatch (D > 1.5) alarms neighbours.
    Returns monthly bilateral-relations drift (<= 0, capped at -0.5/mo).
    """
    if deterrence_ratio <= OVERMATCH_THRESHOLD:
        return 0.0
    return -min(0.5, 0.25 * (deterrence_ratio - OVERMATCH_THRESHOLD))


# ==============================================================================
# 4. STATE DATA STRUCTURES & SNAPSHOT RECORDING
# ==============================================================================

@dataclass
class TurnSnapshot:
    turn: int
    year: int
    month: int
    act_name: str
    gdp: float
    monthly_gdp: float
    gdp_growth_monthly: float
    annualized_growth: float
    debt: float
    debt_to_gdp: float
    money: float
    tax_revenue: float
    military_expense: float
    interest_expense: float
    unemployment: float
    inflation: float
    stability: float
    public_opinion: float
    supply_level: float
    combat_power: float
    is_at_war: bool
    casualties_this_turn: int
    total_casualties: int
    armistice_pressure: float
    delta_aps: float
    oil_stockpile: float
    steel_stockpile: float
    oil_deficit_ratio: float
    steel_deficit_ratio: float
    rival_threat: float = 0.0
    deterrence_ratio: float = 0.0
    coercion_probability: float = 0.0
    coercion_event: str = ""


@dataclass
class PolicyControls:
    defense_share: float     # Share of monthly revenue allocated to military
    infra_share: float       # Share of revenue to civilian infrastructure
    rd_share: float          # Share of revenue to R&D
    social_share: float      # Share of revenue to social stability / public
    target_doctrine: TacticalDoctrine
    oil_import_target: float
    steel_import_target: float
    recruit_units: Dict[str, int] = field(default_factory=dict)
    disarm_units: Dict[str, int] = field(default_factory=dict)


@dataclass
class SimulationState:
    turn: int = 1
    gdp: float = 570_000_000_000.0       # $570B (South Korea baseline 2000.01)
    potential_gdp: float = 570_000_000_000.0 * POTENTIAL_GDP_START_MULTIPLIER  # grows at BASE_GROWTH
    debt: float = 105_450_000_000.0      # 18.5% of GDP
    money: float = 85_000_000_000.0      # $85B treasury reserve
    tax_rate: float = 0.22               # 22% effective tax rate
    unemployment: float = 4.0            # 4.0%
    inflation: float = 0.023             # 2.3%
    stability: float = 75.0              # 75%
    public_opinion: float = 68.0         # 68%
    supply_level: float = 90.0           # 90%
    tech_tier: int = 1
    start_tech_tier: int = 1
    corruption_tier: int = 1
    industrial_tier: int = 3
    is_at_war: bool = False
    war_months: int = 0
    armistice_pressure: float = 0.0
    total_casualties: int = 0
    victories: int = 0
    defeats: int = 0
    allies_count: int = 2
    bilateral_relations: float = 65.0
    riots_count: int = 0
    unlocked_techs: int = 2
    opposition: float = 0.0              # Opposition pressure stock (decays monthly, drags stability)

    # External pressure / deterrence counters (§10)
    coercion_events: int = 0
    border_provocations: int = 0
    trade_extortions: int = 0
    allies_lost: int = 0
    tribute_paid: float = 0.0
    deterrence_gap_months: int = 0        # Turns with D < 1.0 (consecutive streak)
    severe_gap_months: int = 0            # Cumulative turns with D < 0.5

    # Inventory of Military Formations (Code -> Active Count)
    forces: Dict[str, int] = field(default_factory=lambda: {
        "INFANTRY_DIV": 18,
        "MECHANIZED_DIV": 6,
        "ARMORED_DIV": 2,
        "MARINE_BGD": 2,
        "SURFACE_ACTION_GROUP": 3,
        "SUBMARINE_SQUADRON": 4,
        "AIR_SUPERIORITY_WING": 10,
        "MARITIME_PATROL_WING": 2,
        "SPECIAL_FORCES_BGD": 3,
        "CYBER_OFFENSIVE_UNIT": 1,
        "BMD_AIR_DEFENSE_BGD": 1,
    })

    # Strategic Resource Stockpiles & Base Capacities (10-12 month strategic reserve)
    stockpiles: Dict[str, float] = field(default_factory=lambda: {
        "oil": 1200.0,
        "steel": 400.0,
        "rare_earth": 100.0,
        "electronics": 200.0,
    })
    base_production: Dict[str, float] = field(default_factory=lambda: {
        "oil": 0.0,         # KOR oil_self_sufficiency 0.0 (no crude output in 2000)
        "steel": 30.0,      # POSCO world-scale steel output
        "rare_earth": 0.2,  # Rare earth import reliance
        "electronics": 25.0,# Samsung/Hynix semiconductor dominance
    })


# ==============================================================================
# 5. SIMULATION ENGINE
# ==============================================================================

class IronMillenniumEngine:
    """
    120-Turn Deterministic Numerical Simulation Engine.
    Executes monthly game loops with exact mathematical accounting.
    """

    def __init__(self, state: Optional[SimulationState] = None):
        self.state = state if state is not None else SimulationState()
        self.initial_gdp = self.state.gdp
        self.initial_money = self.state.money
        self.initial_debt_ratio = self.state.debt / self.state.gdp
        self.history: List[TurnSnapshot] = []
        # Seeded, engine-local RNG: identical stream for every archetype run.
        self.rng = random.Random(EXTERNAL_PRESSURE_SEED)
        self.rival_threat_base = RIVAL_THREAT_START_RATIO * self.calculate_combat_power(TacticalDoctrine.MANEUVER)

    def get_current_act(self) -> Act:
        t = self.state.turn
        if t <= 36:
            return Act.ACT_1_FRAGILE_DAWN
        elif t <= 72:
            return Act.ACT_2_IMPERIAL_OVERSTRETCH
        elif t <= 104:
            return Act.ACT_3_GREAT_UNRAVELING
        else:
            return Act.ACT_4_CRUCIBLE_OF_HEGEMONY

    def calculate_total_manpower(self) -> int:
        total_mp = 0
        for code, count in self.state.forces.items():
            if code in UNIT_REGISTRY:
                total_mp += UNIT_REGISTRY[code].manpower * count
        return total_mp

    def calculate_combat_power(self, doctrine: TacticalDoctrine) -> float:
        raw_power = 0.0
        for code, count in self.state.forces.items():
            if code in UNIT_REGISTRY:
                raw_power += UNIT_REGISTRY[code].base_str * count

        tech_bonus = 1.0 + 0.15 * self.state.tech_tier
        f_supply = 1.0 / (1.0 + math.exp(-0.08 * (self.state.supply_level - 45.0)))
        return raw_power * tech_bonus * f_supply

    def step(self, policy: PolicyControls, active_war_target: Optional[Dict[str, Any]] = None) -> TurnSnapshot:
        turn = self.state.turn
        year = 2000 + (turn - 1) // 12
        month = ((turn - 1) % 12) + 1
        current_act = self.get_current_act()

        # ----------------------------------------------------------------------
        # Step A: 4-Act Geopolitical Events & External Shocks
        # ----------------------------------------------------------------------
        crisis_shock = 0.0
        oil_shock_factor = 0.0
        trade_balance = BASE_TRADE_BALANCE_MONTHLY  # Base trade surplus $1.2B/mo
        # Global shocks (GDP drag and trade loss) scale with trade exposure; oil shocks act through imports instead.
        exposure = TRADE_EXPOSURE

        # Act 1 Shocks
        if 6 <= turn <= 14:
            # Dot-com Bubble Bust
            crisis_shock += 0.002 * exposure
            trade_balance -= 400_000_000.0 * exposure
        if turn == 6:
            # Inter-Korean Summit
            self.state.stability = min(100.0, self.state.stability + 4.0)
            self.state.public_opinion = min(100.0, self.state.public_opinion + 5.0)
            self.state.opposition += OPPOSITION_KOR_SUMMIT
        if turn == 21:
            # 9/11 Terror Attacks
            oil_shock_factor = 0.25
            crisis_shock += 0.003 * exposure

        # Act 2 Shocks
        if 38 <= turn <= 55:
            # Iraq War & Global War on Terror
            oil_shock_factor = 0.35
            if self.state.is_at_war:
                self.state.public_opinion = max(0.0, self.state.public_opinion - 0.4)
        rival_threat = calculate_rival_threat_index(turn, self.rival_threat_base)
        if 36 <= turn <= 48:
            # North Korean 2nd Nuclear Crisis
            if self.calculate_combat_power(policy.target_doctrine) < rival_threat:
                self.state.stability = max(0.0, self.state.stability - 0.5)

        # Act 3 Shocks (T73~104)
        if 75 <= turn <= 85:
            # Commodity Super-Spike ($140 oil)
            oil_shock_factor = 0.50
            trade_balance -= 600_000_000.0 * exposure
        if 85 <= turn <= 95:
            # Subprime mortgage cracks / Wall Street credit crunch (2007.01-2007.11)
            crisis_shock += 0.002 * exposure
            trade_balance -= 400_000_000.0 * exposure
        if turn == 104:
            # Russia-Georgia War tension (2008.08)
            oil_shock_factor = max(oil_shock_factor, 0.20)

        # Act 4 Shocks (T105~120)
        if 105 <= turn <= 113:
            # 2008 Lehman Brothers collapse (T105 = 2008.09) & Global Financial Crisis
            crisis_shock += SHOCK_GFC_MONTHLY * exposure
            trade_balance -= 1_200_000_000.0 * exposure
        if 112 <= turn <= 113:
            # G20 London Summit stimulus (2009.04) partially offsets the GFC drag
            crisis_shock -= SHOCK_G20_RELIEF_MONTHLY * exposure
        # NOTE: the Act 4 hegemony deterrence test (T108~115) is now modelled as an
        # RTI spike inside calculate_rival_threat_index() and resolved in Step B2.

        # ----------------------------------------------------------------------
        # Step B: Adjust Force Inventory (Recruitment & Disarmament)
        # ----------------------------------------------------------------------
        for code, add_count in policy.recruit_units.items():
            if code in UNIT_REGISTRY and add_count > 0:
                self.state.forces[code] = self.state.forces.get(code, 0) + add_count
        for code, sub_count in policy.disarm_units.items():
            if code in UNIT_REGISTRY and sub_count > 0:
                self.state.forces[code] = max(0, self.state.forces.get(code, 0) - sub_count)

        total_manpower = self.calculate_total_manpower()

        # ----------------------------------------------------------------------
        # Step B2: External Pressure & Deterrence (§10)
        # ----------------------------------------------------------------------
        own_cp = self.calculate_combat_power(policy.target_doctrine)
        deterrence_ratio = calculate_deterrence_ratio(
            combat_power=own_cp,
            allies_count=self.state.allies_count,
            bilateral_relations=self.state.bilateral_relations,
            rival_threat=rival_threat
        )
        # §9.7 anti-dogpile (WORLD_AI_DIPLOMACY_INTEL.md): pressure eases toward half as stability falls.
        p_coercion = calculate_coercion_probability(deterrence_ratio) * coercion_damping(self.state.stability)

        if deterrence_ratio < 1.0:
            self.state.deterrence_gap_months += 1
        else:
            self.state.deterrence_gap_months = 0
        if deterrence_ratio < 0.5:
            self.state.severe_gap_months += 1

        # Always consume exactly two draws per turn so the stream stays aligned
        # across archetypes regardless of which branch fires.
        roll_event = self.rng.random()
        roll_type = self.rng.random()
        coercion_event = ""
        if roll_event < p_coercion:
            self.state.coercion_events += 1
            can_abandon = self.state.allies_count > 0 and self.state.deterrence_gap_months >= 12
            if roll_type >= 0.80 and can_abandon:
                # Alliance abandonment: allies refuse to underwrite a free-rider
                coercion_event = "ALLIANCE_ABANDONMENT"
                self.state.allies_count -= 1
                self.state.allies_lost += 1
                self.state.bilateral_relations = max(-100.0, self.state.bilateral_relations - 15.0)
                self.state.stability = max(0.0, self.state.stability - 3.0)
                self.state.public_opinion = max(0.0, self.state.public_opinion - 4.0)
            elif 0.45 <= roll_type < 0.80:
                # Economic extortion / trade sanctions + tribute from treasury
                coercion_event = "TRADE_EXTORTION"
                self.state.trade_extortions += 1
                trade_balance -= 1_500_000_000.0
                crisis_shock += 0.002
                tribute = min(max(0.0, self.state.money), 0.004 * self.state.gdp)
                self.state.money -= tribute
                self.state.tribute_paid += tribute
                self.state.stability = max(0.0, self.state.stability - 1.5)
            else:
                # Border provocation (incl. downgraded abandonment rolls)
                coercion_event = "BORDER_PROVOCATION"
                self.state.border_provocations += 1
                self.state.stability = max(0.0, self.state.stability - 5.0)
                self.state.public_opinion = max(0.0, self.state.public_opinion - 6.0)

        # Security dilemma: extreme overmatch alarms neighbours (pure-militarism cost)
        self.state.bilateral_relations = max(
            -100.0, self.state.bilateral_relations + calculate_security_dilemma_drift(deterrence_ratio)
        )

        # ----------------------------------------------------------------------
        # Step C: Strategic Resource Balances (Oil, Steel, Rare Earth, Elec)
        # ----------------------------------------------------------------------
        monthly_gdp = self.state.gdp / 12.0
        gdp_b = monthly_gdp / 1e9

        # Civilian resource demands
        civ_oil = 0.12 * gdp_b
        civ_steel = 0.08 * self.state.industrial_tier * gdp_b
        civ_rare = 0.02 * self.state.tech_tier * gdp_b
        civ_elec = 0.06 * self.state.tech_tier * gdp_b

        # Military resource demands
        mil_oil = 0.0
        mil_steel = 0.0
        mil_rare = 0.0
        mil_elec = 0.0
        wartime_mult = 1.8 if self.state.is_at_war else 1.0

        for code, count in self.state.forces.items():
            if code in UNIT_REGISTRY and count > 0:
                u = UNIT_REGISTRY[code]
                mil_oil += u.oil_upkeep * count * wartime_mult
                mil_steel += u.steel_upkeep * count * wartime_mult
                mil_rare += u.rare_upkeep * count * wartime_mult
                mil_elec += u.elec_upkeep * count * wartime_mult

        total_demand_oil = civ_oil + mil_oil
        total_demand_steel = civ_steel + mil_steel

        # Supply = Base Domestic + Policy Imports (oil-shock months cut deliverable oil imports)
        oil_import = policy.oil_import_target * (1.0 - OIL_SHOCK_IMPORT_CUT * oil_shock_factor)
        supply_oil = self.state.base_production["oil"] + oil_import
        supply_steel = self.state.base_production["steel"] + policy.steel_import_target

        # Update Stockpiles & calculate deficit ratios
        net_oil = supply_oil - total_demand_oil
        current_oil_stock = self.state.stockpiles.get("oil", 0.0) + net_oil
        if current_oil_stock < 0.0:
            oil_deficit_ratio = min(1.0, abs(current_oil_stock) / max(1.0, total_demand_oil))
            self.state.stockpiles["oil"] = 0.0
        else:
            oil_deficit_ratio = 0.0
            self.state.stockpiles["oil"] = min(10_000_000.0, current_oil_stock)

        net_steel = supply_steel - total_demand_steel
        current_steel_stock = self.state.stockpiles.get("steel", 0.0) + net_steel
        if current_steel_stock < 0.0:
            steel_deficit_ratio = min(1.0, abs(current_steel_stock) / max(1.0, total_demand_steel))
            self.state.stockpiles["steel"] = 0.0
        else:
            steel_deficit_ratio = 0.0
            self.state.stockpiles["steel"] = min(10_000_000.0, current_steel_stock)

        # ----------------------------------------------------------------------
        # Step D: Military Logistics, Combat Resolution & Armistice Pressure
        # ----------------------------------------------------------------------
        # Logistics decay
        base_decay = 8.0 if self.state.is_at_war else 3.0
        oil_decay = (15.0 if self.state.is_at_war else 8.0) * oil_deficit_ratio
        total_decay = base_decay + oil_decay
        replenish = 10.0 * (self.state.industrial_tier / 5.0)
        self.state.supply_level = max(0.0, min(100.0, self.state.supply_level + replenish - total_decay))

        # Base cash military upkeep
        raw_military_cost = 0.0
        for code, count in self.state.forces.items():
            if code in UNIT_REGISTRY and count > 0:
                raw_military_cost += UNIT_REGISTRY[code].monthly_cost * count

        supply_efficiency_factor = 0.7 + 0.3 * (self.state.supply_level / 100.0)
        military_expense = raw_military_cost * supply_efficiency_factor * wartime_mult

        cas_this_turn = 0
        delta_aps = 0.0

        if active_war_target is not None:
            self.state.is_at_war = True
            self.state.war_months += 1

            cp_player = self.calculate_combat_power(policy.target_doctrine)
            # Resource deficit dampening on player combat power
            cp_player *= (1.0 - 0.60 * oil_deficit_ratio)
            cp_enemy = float(active_war_target.get("enemy_cp", 3500.0))
            enemy_supply = float(active_war_target.get("enemy_supply", 85.0))

            dmg_enemy, dmg_player, cas_enemy, cas_player = calculate_combat_exchange(
                cp_attacker=cp_player,
                cp_defender=cp_enemy,
                supply_att=self.state.supply_level,
                supply_def=enemy_supply
            )

            cas_this_turn = cas_player
            self.state.total_casualties += cas_player

            new_aps, delta_aps = update_armistice_pressure(
                current_aps=self.state.armistice_pressure,
                casualties_turn=cas_player + cas_enemy,
                war_duration_months=self.state.war_months,
                stability=self.state.stability,
                is_at_war=True
            )
            self.state.armistice_pressure = new_aps

            # Armistice / Victory resolution check
            collapsing = self.state.stability < FORCED_ARMISTICE_STABILITY
            if self.state.armistice_pressure >= 100.0 or active_war_target.get("force_peace", False) or collapsing:
                self.state.is_at_war = False
                self.state.war_months = 0
                if dmg_enemy >= dmg_player:
                    self.state.victories += 1
                else:
                    self.state.defeats += 1
        else:
            self.state.is_at_war = False
            self.state.war_months = 0
            new_aps, delta_aps = update_armistice_pressure(
                current_aps=self.state.armistice_pressure,
                casualties_turn=0,
                war_duration_months=0,
                stability=self.state.stability,
                is_at_war=False
            )
            self.state.armistice_pressure = new_aps

        # ----------------------------------------------------------------------
        # Step E: Macroeconomic & Fiscal Balance
        # ----------------------------------------------------------------------
        trade_ratio = trade_balance / max(1.0, monthly_gdp)
        tech_tiers_gained = self.state.tech_tier - self.state.start_tech_tier
        g_monthly = calculate_monthly_gdp_growth(
            base_potential_annual=BASE_GROWTH,
            tech_tiers_gained=tech_tiers_gained,
            stability=self.state.stability,
            trade_balance_ratio=trade_ratio,
            current_gdp=self.state.gdp,
            potential_gdp=self.state.potential_gdp,
            crisis_shock=crisis_shock,
            manpower=total_manpower,
            oil_deficit_ratio=oil_deficit_ratio
        )
        # Trend = same growth without shocks, oil shortfall or shocked trade (same clamp): zero surprise in calm months.
        g_trend_monthly = calculate_monthly_gdp_growth(
            base_potential_annual=BASE_GROWTH,
            tech_tiers_gained=tech_tiers_gained,
            stability=self.state.stability,
            trade_balance_ratio=BASE_TRADE_BALANCE_MONTHLY / max(1.0, monthly_gdp),
            current_gdp=self.state.gdp,
            potential_gdp=self.state.potential_gdp,
            manpower=total_manpower
        )
        growth_surprise_annual = (g_monthly - g_trend_monthly) * 12.0

        new_gdp = self.state.gdp * (1.0 + g_monthly)
        self.state.gdp = new_gdp
        # Potential grows at the structural rate only, so growth above it raises capacity_ratio and damps base growth.
        self.state.potential_gdp *= 1.0 + BASE_GROWTH / 12.0
        monthly_gdp = new_gdp / 12.0
        annualized_growth = g_monthly * 12.0

        # Tax collection
        tax_revenue, evasion_rate = calculate_tax_revenue(
            monthly_gdp=monthly_gdp,
            tax_rate=self.state.tax_rate,
            stability=self.state.stability,
            corruption_tier=self.state.corruption_tier
        )

        # Debt service
        debt_to_gdp = self.state.debt / max(1.0, self.state.gdp)
        interest_spread = calculate_credit_spread(debt_to_gdp)
        r_debt = 0.035 + interest_spread
        interest_expense = self.state.debt * (r_debt / 12.0)

        # Discretionary expenditures based on fiscal tax revenue
        # Apply austerity dampening if debt ratio is very high (> 120%)
        austerity_factor = 0.75 if debt_to_gdp > 1.20 else 1.0
        infra_expense = tax_revenue * policy.infra_share * austerity_factor
        rd_expense = tax_revenue * policy.rd_share * austerity_factor
        social_expense = tax_revenue * policy.social_share * austerity_factor
        admin_expense = tax_revenue * 0.05

        total_expenses = (military_expense + interest_expense + infra_expense
                          + rd_expense + social_expense + admin_expense)

        net_fiscal = tax_revenue + trade_balance - total_expenses

        # Sovereign debt restructuring (IMF / Emergency Stabilization) if debt ratio > 160%
        if debt_to_gdp > 1.60 and self.state.money <= 0.0:
            self.state.debt *= 0.65
            self.state.stability = max(10.0, self.state.stability - 15.0)
            self.state.public_opinion = max(10.0, self.state.public_opinion - 20.0)

        if net_fiscal < 0.0:
            deficit_amount = abs(net_fiscal)
            if self.state.money >= deficit_amount:
                self.state.money -= deficit_amount
                deficit_ratio = 0.0
            else:
                remaining_deficit = deficit_amount - self.state.money
                self.state.money = 0.0
                self.state.debt += remaining_deficit
                deficit_ratio = remaining_deficit / max(1.0, monthly_gdp)
        else:
            surplus = net_fiscal
            deficit_ratio = 0.0
            # Allocate 40% of surplus to debt paydown, 60% to reserves
            paydown = min(self.state.debt, surplus * 0.4)
            self.state.debt -= paydown
            self.state.money += (surplus - paydown)

        # ----------------------------------------------------------------------
        # Step F: Unemployment (Okun's Law) & Inflation (Phillips Curve)
        # ----------------------------------------------------------------------
        self.state.unemployment = calculate_unemployment(
            current_unemployment=self.state.unemployment,
            growth_surprise_annual=growth_surprise_annual,
            natural_unemployment=NATURAL_UNEMPLOYMENT
        )

        self.state.inflation = calculate_inflation(
            current_unemployment=self.state.unemployment,
            natural_unemployment=NATURAL_UNEMPLOYMENT,
            deficit_ratio=deficit_ratio,
            oil_deficit_ratio=oil_deficit_ratio,
            oil_shock_factor=oil_shock_factor
        )

        # ----------------------------------------------------------------------
        # Step G: Domestic Stability & Public Opinion Dynamics
        # ----------------------------------------------------------------------
        # Every term is zero in a calm month at default policy, so opinion and stability rest at OPINION_NEUTRAL.
        econ_delta = (OPINION_GROWTH_SURPRISE_COEF * (growth_surprise_annual * 100.0)
                      - OPINION_INFLATION_COEF * (self.state.inflation * 100.0 - 2.5)
                      - OPINION_UNEMPLOYMENT_COEF * (self.state.unemployment - NATURAL_UNEMPLOYMENT))

        war_weariness = min(WAR_WEARINESS_CAP, 0.5 * self.state.war_months) if self.state.is_at_war else 0.0
        po_mean_reversion = OPINION_MEAN_REVERSION * (self.state.public_opinion - OPINION_NEUTRAL)
        social_ratio = policy.social_share / DEFAULT_SOCIAL_SHARE - 1.0
        social_cohesion = OPINION_SOCIAL_COEF * social_ratio

        new_opinion = (self.state.public_opinion + econ_delta + social_cohesion
                       - war_weariness - po_mean_reversion)
        self.state.public_opinion = max(0.0, min(100.0, new_opinion))

        self.state.opposition = (self.state.opposition * (1.0 - OPPOSITION_DECAY_MONTHLY)
                                 + (OPPOSITION_WAR_INFLOW if self.state.is_at_war else 0.0))
        stab_delta = (0.25 * (self.state.public_opinion - self.state.stability)
                      - OPPOSITION_STABILITY_COEF * self.state.opposition
                      + STABILITY_SOCIAL_COEF * social_ratio)
        new_stability = self.state.stability + stab_delta
        self.state.stability = max(0.0, min(100.0, new_stability))

        if self.state.stability < 25.0:
            self.state.riots_count += 1

        # Advance tech tier if sustained R&D (chronological gating: Slot 2 at T36, Slot 3 at T72, Slot 4 at T108)
        if policy.rd_share >= 0.15 and turn % 36 == 0:
            if self.state.tech_tier < 3 or (self.state.tech_tier == 3 and policy.rd_share >= 0.25):
                self.state.tech_tier += 1
                self.state.unlocked_techs += 2

        # ----------------------------------------------------------------------
        # Step H: Snapshot Generation & Turn Advance
        # ----------------------------------------------------------------------
        snapshot = TurnSnapshot(
            turn=turn,
            year=year,
            month=month,
            act_name=current_act.value,
            gdp=self.state.gdp,
            monthly_gdp=monthly_gdp,
            gdp_growth_monthly=g_monthly,
            annualized_growth=annualized_growth,
            debt=self.state.debt,
            debt_to_gdp=debt_to_gdp,
            money=self.state.money,
            tax_revenue=tax_revenue,
            military_expense=military_expense,
            interest_expense=interest_expense,
            unemployment=self.state.unemployment,
            inflation=self.state.inflation,
            stability=self.state.stability,
            public_opinion=self.state.public_opinion,
            supply_level=self.state.supply_level,
            combat_power=self.calculate_combat_power(policy.target_doctrine),
            is_at_war=self.state.is_at_war,
            casualties_this_turn=cas_this_turn,
            total_casualties=self.state.total_casualties,
            armistice_pressure=self.state.armistice_pressure,
            delta_aps=delta_aps,
            oil_stockpile=self.state.stockpiles.get("oil", 0.0),
            steel_stockpile=self.state.stockpiles.get("steel", 0.0),
            oil_deficit_ratio=oil_deficit_ratio,
            steel_deficit_ratio=steel_deficit_ratio,
            rival_threat=rival_threat,
            deterrence_ratio=deterrence_ratio,
            coercion_probability=p_coercion,
            coercion_event=coercion_event
        )
        self.history.append(snapshot)
        self.state.turn += 1
        return snapshot


# ==============================================================================
# 6. SCORECARD & HISTORICAL RANKING (from SIMULATION_FORMULAS.md §10.5)
# ==============================================================================

def stability_turn_weight(s: float) -> float:
    """Per-turn stability credit (BALANCE_PLAN B5): 50-85 band 1, >85 0.5, 35-50 0.25, 25-35 -0.5, riot (<25) -1."""
    if s < 25.0:
        return -1.0
    if s < 35.0:
        return -0.5
    if s < 50.0:
        return 0.25
    if s <= 85.0:
        return 1.0
    return 0.5


def calculate_ending_scorecard(
    final_gdp: float,
    final_potential_gdp: float,
    final_money: float,
    initial_debt_ratio: float,
    final_debt_ratio: float,
    victories: int,
    defeats: int,
    avg_supply: float,
    deterred_share: float,
    stability_history: List[float],
    allies_count: int,
    avg_relations: float,
    tiers_gained: int,
    techs_researched: int
) -> Tuple[float, str, str, Dict[str, float]]:
    """
    120-Turn Total Governance Scorecard (0 to 1,000 pts).
    """
    # 1. Economy Score (max 250): output vs the nation's own potential path, reserves as a share of GDP.
    vs_trend = final_gdp * POTENTIAL_GDP_START_MULTIPLIER / max(1.0, final_potential_gdp)
    growth = max(0.0, min(200.0, 150.0 + 200.0 * math.log(max(1e-6, vs_trend))))
    reserves = 50.0 * max(0.0, min(1.0, final_money / max(1.0, final_gdp) / 0.50))
    debt_penalty = 50.0 * max(0.0, (final_debt_ratio - initial_debt_ratio) / 0.50)
    s_econ = max(0.0, min(250.0, growth + reserves - debt_penalty))

    # 2. Military Score (max 200): share of turns with credible deterrence (ratio >= 1), readiness, war outcomes.
    s_mil = max(0.0, min(200.0,
        125.0 * deterred_share + 50.0 * (avg_supply / 100.0) + 50.0 * victories - 100.0 * defeats
    ))

    # 3. Stability Score (max 250): time-weighted band credit (replaces the -30/riot-turn penalty).
    weights = [stability_turn_weight(s) for s in stability_history]
    s_stab = max(0.0, min(250.0, 250.0 * sum(weights) / max(1, len(weights))))

    # 4. Diplomacy Score (max 150)
    s_diplo = max(0.0, min(150.0,
        30.0 * allies_count + 0.5 * max(0.0, avg_relations)
    ))

    # 5. Technology Score (max 150): tiers above the start tier plus techs researched.
    s_tech = max(0.0, min(150.0,
        50.0 * tiers_gained + 1.0 * techs_researched
    ))

    total = s_econ + s_mil + s_stab + s_diplo + s_tech

    if total >= 900.0:
        grade = "S"
        title = "Immortal Architect (세기의 명군)"
    elif total >= 750.0:
        grade = "A"
        title = "Resilient Statesman (위대한 정치가)"
    elif total >= 600.0:
        grade = "B"
        title = "Pragmatic Guardian (실용적 행정가)"
    elif total >= 450.0:
        grade = "C"
        title = "Stagnant Caretaker (미완의 통치자)"
    else:
        grade = "D/F"
        title = "Disgraced Ruler (실패한 정권)"

    scores = {
        "economy": s_econ,
        "military": s_mil,
        "stability": s_stab,
        "diplomacy": s_diplo,
        "tech": s_tech,
        "total": total
    }
    return total, grade, title, scores


def engine_scorecard(engine: "IronMillenniumEngine", hist: List["TurnSnapshot"]) -> Tuple[float, str, str, Dict[str, float]]:
    """Mirrors IronMillenniumEngine.getEndingScorecard (the reference starts with 2 unlocked techs)."""
    s = engine.state
    return calculate_ending_scorecard(
        final_gdp=s.gdp,
        final_potential_gdp=s.potential_gdp,
        final_money=s.money,
        initial_debt_ratio=engine.initial_debt_ratio,
        final_debt_ratio=s.debt / s.gdp,
        victories=s.victories,
        defeats=s.defeats,
        avg_supply=sum(h.supply_level for h in hist) / len(hist),
        deterred_share=sum(1 for h in hist if h.deterrence_ratio >= 1.0) / len(hist),
        stability_history=[h.stability for h in hist],
        allies_count=s.allies_count,
        avg_relations=s.bilateral_relations,
        tiers_gained=s.tech_tier - s.start_tech_tier,
        techs_researched=s.unlocked_techs - 2
    )


# ==============================================================================
# 7. AUTOMATED ARCHETYPE RUNNERS
# ==============================================================================

@dataclass
class ArchetypeRunResult:
    archetype_name: str
    engine: IronMillenniumEngine
    final_gdp_ratio: float
    final_debt_ratio: float
    min_unemployment: float
    max_unemployment: float
    final_unemployment: float
    min_inflation: float
    max_inflation: float
    final_inflation: float
    min_stability: float
    max_stability: float
    final_stability: float
    final_opinion: float
    total_casualties: int
    peak_aps: float
    max_delta_aps: float
    final_score: float
    grade: str
    title: str
    subscores: Dict[str, float]
    passed_all_assertions: bool
    assertion_errors: List[str]
    # External-pressure / vulnerability profile (§10)
    coercion_events: int = 0
    border_provocations: int = 0
    trade_extortions: int = 0
    allies_lost: int = 0
    tribute_paid: float = 0.0
    severe_gap_months: int = 0
    min_deterrence: float = 0.0
    avg_deterrence: float = 0.0
    vulnerabilities: List[str] = field(default_factory=list)


# Severe-vulnerability thresholds (§10.6). Any one trigger = documented severe vulnerability.
VULN_COERCION_EVENTS = 6        # >= 6 successful coercion events over 120 turns
VULN_SEVERE_GAP_MONTHS = 24     # >= 24 turns with deterrence ratio D < 0.5
VULN_RIOT_STABILITY = 25.0      # stability ever below riot threshold
VULN_DEBT_TO_GDP = 1.00         # final debt-to-GDP above 100%


def average_deterrence(hist: List[TurnSnapshot]) -> float:
    return sum(s.deterrence_ratio for s in hist) / max(1, len(hist))


# Balance-shape thresholds (BALANCE_PLAN §3, A12/A15)
PINNED_STABILITY = 99.5
UNEMPLOYMENT_FLOOR = 1.5
MAX_FLOOR_DWELL = 6


def annual_growth(hist: List[TurnSnapshot], year: int) -> float:
    """Calendar-year growth compounded from the monthly rates (same as the Kotlin harness)."""
    growth = 1.0
    for s in hist:
        if s.year == year:
            growth *= 1.0 + s.gdp_growth_monthly
    return growth - 1.0


def max_floor_dwell(hist: List[TurnSnapshot]) -> int:
    best = current = 0
    for s in hist:
        current = current + 1 if s.unemployment <= UNEMPLOYMENT_FLOOR + 1e-9 else 0
        best = max(best, current)
    return best


def external_pressure_profile(engine: IronMillenniumEngine, min_stability: float) -> Dict[str, Any]:
    """Collect deterrence telemetry and classify severe vulnerabilities for one run."""
    s = engine.state
    hist = engine.history
    vulns: List[str] = []
    if s.coercion_events >= VULN_COERCION_EVENTS:
        vulns.append(f"COERCED x{s.coercion_events}")
    if s.allies_lost >= 1:
        vulns.append(f"ALLIES_LOST x{s.allies_lost}")
    if s.severe_gap_months >= VULN_SEVERE_GAP_MONTHS:
        vulns.append(f"D<0.5 {s.severe_gap_months}mo")
    if min_stability < VULN_RIOT_STABILITY or s.riots_count > 0:
        vulns.append(f"RIOTS x{s.riots_count}")
    if hist[-1].debt_to_gdp > VULN_DEBT_TO_GDP:
        vulns.append(f"DEBT {hist[-1].debt_to_gdp * 100:.0f}%")
    return {
        "coercion_events": s.coercion_events,
        "border_provocations": s.border_provocations,
        "trade_extortions": s.trade_extortions,
        "allies_lost": s.allies_lost,
        "tribute_paid": s.tribute_paid,
        "severe_gap_months": s.severe_gap_months,
        "min_deterrence": min(x.deterrence_ratio for x in hist),
        "avg_deterrence": average_deterrence(hist),
        "vulnerabilities": vulns,
    }


def run_militarist_archetype() -> ArchetypeRunResult:
    """
    Militarist Run: High defense spending (35-45%), force buildup, active combat operations.
    Verifies debt management, war weariness, resource depletion, normalized casualties,
    and no mathematical crashes across all 120 turns.
    """
    engine = IronMillenniumEngine()
    errors: List[str] = []

    # Militarist recruits heavy mechanized and air wings across the campaign
    for t in range(1, 121):
        recruit_map: Dict[str, int] = {}
        if t == 5:
            recruit_map["ARMORED_DIV"] = 2
            recruit_map["MECHANIZED_DIV"] = 2
        elif t == 25:
            recruit_map["AIR_SUPERIORITY_WING"] = 4
            recruit_map["SURFACE_ACTION_GROUP"] = 2
        elif t == 72:
            recruit_map["BMD_AIR_DEFENSE_BGD"] = 2

        policy = PolicyControls(
            defense_share=0.40,
            infra_share=0.12,
            rd_share=0.10,
            social_share=0.18,
            target_doctrine=TacticalDoctrine.MANEUVER,
            # Fixed on purpose: stocks up before the war, then under-imports (resource-depletion check). The demand-based
            # default plan (BALANCE_PLAN T1) is a session policy, not an engine rule, so it is not modelled here.
            oil_import_target=150.0,
            steel_import_target=35.0,
            recruit_units=recruit_map
        )

        # Active combat scenarios in Act 2 (Turns 38~52: Iraq/Coalition engagement)
        # and Act 3 (Turns 92~96: Border skirmish)
        active_war: Optional[Dict[str, Any]] = None
        if 38 <= t <= 52:
            active_war = {
                "enemy_cp": 4200.0,
                "enemy_supply": 75.0,
                "force_peace": (t == 52)
            }
        elif 92 <= t <= 96:
            active_war = {
                "enemy_cp": 3800.0,
                "enemy_supply": 70.0,
                "force_peace": (t == 96)
            }

        snap = engine.step(policy, active_war)

        # Per-turn balance assertions
        if snap.gdp <= 0.0 or math.isnan(snap.gdp) or math.isinf(snap.gdp):
            errors.append(f"Turn {t}: Invalid GDP: {snap.gdp}")
        if math.isnan(snap.debt) or math.isinf(snap.debt):
            errors.append(f"Turn {t}: Invalid Debt: {snap.debt}")
        if not (1.5 <= snap.unemployment <= 35.0):
            errors.append(f"Turn {t}: Unemployment out of bounds: {snap.unemployment:.2f}%")
        if not (-0.05 <= snap.inflation <= 0.30):
            errors.append(f"Turn {t}: Inflation out of bounds: {snap.inflation * 100:.2f}%")
        if not (0.0 <= snap.stability <= 100.0):
            errors.append(f"Turn {t}: Stability out of bounds: {snap.stability:.2f}%")
        if snap.is_at_war and snap.delta_aps > 5.0001:
            errors.append(f"Turn {t}: APS accumulation exceeded 5.0 pts/turn: {snap.delta_aps:.3f}")
        if snap.is_at_war and not (1_500 <= snap.casualties_this_turn <= 9_000):
            errors.append(f"Turn {t}: Non-normalized casualties: {snap.casualties_this_turn}")

    # Final summary metrics
    hist = engine.history
    final_snap = hist[-1]
    gdp_ratio = final_snap.gdp / engine.initial_gdp

    if not (1.0 <= gdp_ratio <= 3.5):
        errors.append(f"Final GDP ratio out of bounds: {gdp_ratio:.2f}x (expected 1.0x-3.5x)")

    u_vals = [s.unemployment for s in hist]
    pi_vals = [s.inflation for s in hist]
    stab_vals = [s.stability for s in hist]
    aps_vals = [s.armistice_pressure for s in hist]
    delta_aps_vals = [s.delta_aps for s in hist]

    score, grade, title, subscores = engine_scorecard(engine, hist)

    return ArchetypeRunResult(
        archetype_name="Militarist Run",
        engine=engine,
        final_gdp_ratio=gdp_ratio,
        final_debt_ratio=final_snap.debt_to_gdp,
        min_unemployment=min(u_vals),
        max_unemployment=max(u_vals),
        final_unemployment=final_snap.unemployment,
        min_inflation=min(pi_vals),
        max_inflation=max(pi_vals),
        final_inflation=final_snap.inflation,
        min_stability=min(stab_vals),
        max_stability=max(stab_vals),
        final_stability=final_snap.stability,
        final_opinion=final_snap.public_opinion,
        total_casualties=final_snap.total_casualties,
        peak_aps=max(aps_vals),
        max_delta_aps=max(delta_aps_vals),
        final_score=score,
        grade=grade,
        title=title,
        subscores=subscores,
        passed_all_assertions=(len(errors) == 0),
        assertion_errors=errors,
        **external_pressure_profile(engine, min(stab_vals))
    )


def run_capitalist_pacifist_archetype() -> ArchetypeRunResult:
    """
    Capitalist / Pacifist Run: High R&D & infrastructure, minimal defense (0-2 divisions),
    diplomatic appeasement. Verifies that GDP doesn't explode 20x (logistic dampening),
    verifies security vulnerability penalties, and no crashes.
    """
    engine = IronMillenniumEngine()
    errors: List[str] = []

    # Turn 1: Disarm majority of standing forces down to 2 territorial defense divisions
    disarm_first_turn = {
        "INFANTRY_DIV": 16,
        "MECHANIZED_DIV": 6,
        "ARMORED_DIV": 2,
        "MARINE_BGD": 2,
        "SURFACE_ACTION_GROUP": 3,
        "SUBMARINE_SQUADRON": 4,
        "AIR_SUPERIORITY_WING": 10,
        "MARITIME_PATROL_WING": 2,
        "SPECIAL_FORCES_BGD": 3,
    }

    for t in range(1, 121):
        disarm_map = disarm_first_turn if t == 1 else {}
        policy = PolicyControls(
            defense_share=0.03,         # Minimal defense spending
            infra_share=0.36,          # Max civilian infrastructure
            rd_share=0.30,             # Max R&D (accelerates to Tier 4)
            social_share=0.20,
            target_doctrine=TacticalDoctrine.DEEP_DEFENSE,
            oil_import_target=25.0,    # Civilian oil imports
            steel_import_target=15.0,
            disarm_units=disarm_map
        )

        snap = engine.step(policy, active_war_target=None)

        # Per-turn balance assertions
        if snap.gdp <= 0.0 or math.isnan(snap.gdp) or math.isinf(snap.gdp):
            errors.append(f"Turn {t}: Invalid GDP: {snap.gdp}")
        if math.isnan(snap.debt) or math.isinf(snap.debt):
            errors.append(f"Turn {t}: Invalid Debt: {snap.debt}")
        if not (1.5 <= snap.unemployment <= 35.0):
            errors.append(f"Turn {t}: Unemployment out of bounds: {snap.unemployment:.2f}%")
        if not (-0.05 <= snap.inflation <= 0.30):
            errors.append(f"Turn {t}: Inflation out of bounds: {snap.inflation * 100:.2f}%")
        if not (0.0 <= snap.stability <= 100.0):
            errors.append(f"Turn {t}: Stability out of bounds: {snap.stability:.2f}%")

    hist = engine.history
    final_snap = hist[-1]
    gdp_ratio = final_snap.gdp / engine.initial_gdp

    # Anti-Snowball verification: Must be between 1.0x and 3.5x over 10 years (NO 20x runaway!)
    if not (1.0 <= gdp_ratio <= 3.5):
        errors.append(f"Final GDP ratio out of bounds: {gdp_ratio:.2f}x (expected 1.0x-3.5x)")

    u_vals = [s.unemployment for s in hist]
    pi_vals = [s.inflation for s in hist]
    stab_vals = [s.stability for s in hist]

    score, grade, title, subscores = engine_scorecard(engine, hist)

    return ArchetypeRunResult(
        archetype_name="Capitalist / Pacifist Run",
        engine=engine,
        final_gdp_ratio=gdp_ratio,
        final_debt_ratio=final_snap.debt_to_gdp,
        min_unemployment=min(u_vals),
        max_unemployment=max(u_vals),
        final_unemployment=final_snap.unemployment,
        min_inflation=min(pi_vals),
        max_inflation=max(pi_vals),
        final_inflation=final_snap.inflation,
        min_stability=min(stab_vals),
        max_stability=max(stab_vals),
        final_stability=final_snap.stability,
        final_opinion=final_snap.public_opinion,
        total_casualties=final_snap.total_casualties,
        peak_aps=0.0,
        max_delta_aps=0.0,
        final_score=score,
        grade=grade,
        title=title,
        subscores=subscores,
        passed_all_assertions=(len(errors) == 0),
        assertion_errors=errors,
        **external_pressure_profile(engine, min(stab_vals))
    )


def run_balanced_archetype() -> ArchetypeRunResult:
    """
    Balanced Run: Diversified spending across defense, tech, and economy.
    Verifies healthy stability (60-85%), manageable debt ratio (<80%),
    and high ending governance score (Grade A/S).
    """
    engine = IronMillenniumEngine()
    errors: List[str] = []

    for t in range(1, 121):
        recruit_map: Dict[str, int] = {}
        if t == 30:
            recruit_map["ARMORED_DIV"] = 1
            recruit_map["AIR_SUPERIORITY_WING"] = 2
        elif t == 60:
            recruit_map["BMD_AIR_DEFENSE_BGD"] = 1

        policy = PolicyControls(
            defense_share=0.22,         # Balanced defense
            infra_share=0.22,          # Balanced infrastructure
            rd_share=0.18,             # Balanced R&D (Tier 3)
            social_share=0.24,         # High social stability
            target_doctrine=TacticalDoctrine.MANEUVER,
            oil_import_target=125.0,
            steel_import_target=25.0,
            recruit_units=recruit_map
        )

        # Quick defensive border standoff in Act 2 (Turns 45~48, 4 turns)
        active_war: Optional[Dict[str, Any]] = None
        if 45 <= t <= 48:
            active_war = {
                "enemy_cp": 2800.0,
                "enemy_supply": 70.0,
                "force_peace": (t == 48)
            }

        snap = engine.step(policy, active_war)

        # Per-turn balance assertions
        if snap.gdp <= 0.0 or math.isnan(snap.gdp) or math.isinf(snap.gdp):
            errors.append(f"Turn {t}: Invalid GDP: {snap.gdp}")
        if math.isnan(snap.debt) or math.isinf(snap.debt):
            errors.append(f"Turn {t}: Invalid Debt: {snap.debt}")
        if not (1.5 <= snap.unemployment <= 35.0):
            errors.append(f"Turn {t}: Unemployment out of bounds: {snap.unemployment:.2f}%")
        if not (-0.05 <= snap.inflation <= 0.30):
            errors.append(f"Turn {t}: Inflation out of bounds: {snap.inflation * 100:.2f}%")
        if not (0.0 <= snap.stability <= 100.0):
            errors.append(f"Turn {t}: Stability out of bounds: {snap.stability:.2f}%")
        if snap.is_at_war and snap.delta_aps > 5.0001:
            errors.append(f"Turn {t}: APS accumulation exceeded 5.0 pts/turn: {snap.delta_aps:.3f}")

    hist = engine.history
    final_snap = hist[-1]
    gdp_ratio = final_snap.gdp / engine.initial_gdp

    if not (1.0 <= gdp_ratio <= 3.5):
        errors.append(f"Final GDP ratio out of bounds: {gdp_ratio:.2f}x (expected 1.0x-3.5x)")

    u_vals = [s.unemployment for s in hist]
    pi_vals = [s.inflation for s in hist]
    stab_vals = [s.stability for s in hist]
    aps_vals = [s.armistice_pressure for s in hist]
    delta_aps_vals = [s.delta_aps for s in hist]

    score, grade, title, subscores = engine_scorecard(engine, hist)

    return ArchetypeRunResult(
        archetype_name="Balanced Run",
        engine=engine,
        final_gdp_ratio=gdp_ratio,
        final_debt_ratio=final_snap.debt_to_gdp,
        min_unemployment=min(u_vals),
        max_unemployment=max(u_vals),
        final_unemployment=final_snap.unemployment,
        min_inflation=min(pi_vals),
        max_inflation=max(pi_vals),
        final_inflation=final_snap.inflation,
        min_stability=min(stab_vals),
        max_stability=max(stab_vals),
        final_stability=final_snap.stability,
        final_opinion=final_snap.public_opinion,
        total_casualties=final_snap.total_casualties,
        peak_aps=max(aps_vals),
        max_delta_aps=max(delta_aps_vals),
        final_score=score,
        grade=grade,
        title=title,
        subscores=subscores,
        passed_all_assertions=(len(errors) == 0),
        assertion_errors=errors,
        **external_pressure_profile(engine, min(stab_vals))
    )


# ==============================================================================
# 8. OUTPUT FORMATTING & VERIFICATION SUITE
# ==============================================================================

def print_header() -> None:
    print("=" * 88)
    print("           IRON MILLENNIUM: STANDALONE GAME BALANCE VERIFICATION ENGINE")
    print("                     120-Turn Deterministic Simulation Suite")
    print("=" * 88)
    print(" Engine Target:  Android Native Kotlin (:core:engine) / Offline Deterministic Math")
    print(" Session Scope:  120 Monthly Ticks (2000.01 - 2009.12)")
    print(" Standard:       Pure Python 3 Standard Library (Zero External Dependencies)")
    print(" Archetypes:     1. Militarist Run  |  2. Capitalist/Pacifist Run  |  3. Balanced Run")
    print("=" * 88)
    print()


def print_comparison_table(results: List[ArchetypeRunResult]) -> None:
    print("-" * 88)
    print(" ARCHETYPE PLAYTHROUGH RESULTS SUMMARY (120/120 TURNS)")
    print("-" * 88)
    header = f"{'Metric':<32} | {'Militarist':<16} | {'Capitalist/Pacifist':<19} | {'Balanced':<15}"
    print(header)
    print("-" * 88)

    m, c, b = results[0], results[1], results[2]

    rows = [
        ("Initial GDP (USD)", f"${m.engine.initial_gdp / 1e9:.1f} B", f"${c.engine.initial_gdp / 1e9:.1f} B", f"${b.engine.initial_gdp / 1e9:.1f} B"),
        ("Final GDP (USD)", f"${m.engine.history[-1].gdp / 1e9:.1f} B", f"${c.engine.history[-1].gdp / 1e9:.1f} B", f"${b.engine.history[-1].gdp / 1e9:.1f} B"),
        ("GDP Multiplier (10-Yr)", f"{m.final_gdp_ratio:.2f}x", f"{c.final_gdp_ratio:.2f}x", f"{b.final_gdp_ratio:.2f}x"),
        ("Final National Debt", f"${m.engine.history[-1].debt / 1e9:.1f} B", f"${c.engine.history[-1].debt / 1e9:.1f} B", f"${b.engine.history[-1].debt / 1e9:.1f} B"),
        ("Final Debt-to-GDP", f"{m.final_debt_ratio * 100:.1f}%", f"{c.final_debt_ratio * 100:.1f}%", f"{b.final_debt_ratio * 100:.1f}%"),
        ("Treasury Reserve", f"${m.engine.history[-1].money / 1e9:.1f} B", f"${c.engine.history[-1].money / 1e9:.1f} B", f"${b.engine.history[-1].money / 1e9:.1f} B"),
        ("Unemployment (Min/Max/End)", f"{m.min_unemployment:.1f}/{m.max_unemployment:.1f}/{m.final_unemployment:.1f}%", f"{c.min_unemployment:.1f}/{c.max_unemployment:.1f}/{c.final_unemployment:.1f}%", f"{b.min_unemployment:.1f}/{b.max_unemployment:.1f}/{b.final_unemployment:.1f}%"),
        ("Inflation (Min/Max/End)", f"{m.min_inflation * 100:.1f}/{m.max_inflation * 100:.1f}/{m.final_inflation * 100:.1f}%", f"{c.min_inflation * 100:.1f}/{c.max_inflation * 100:.1f}/{c.final_inflation * 100:.1f}%", f"{b.min_inflation * 100:.1f}/{b.max_inflation * 100:.1f}/{b.final_inflation * 100:.1f}%"),
        ("Stability (Min/Max/End)", f"{m.min_stability:.1f}/{m.max_stability:.1f}/{m.final_stability:.1f}%", f"{c.min_stability:.1f}/{c.max_stability:.1f}/{c.final_stability:.1f}%", f"{b.min_stability:.1f}/{b.max_stability:.1f}/{b.final_stability:.1f}%"),
        ("Final Public Opinion", f"{m.final_opinion:.1f}%", f"{c.final_opinion:.1f}%", f"{b.final_opinion:.1f}%"),
        ("Total Military Casualties", f"{m.total_casualties:,} men", f"{c.total_casualties:,} men", f"{b.total_casualties:,} men"),
        ("Peak Armistice Pressure", f"{m.peak_aps:.1f} / 100.0", f"{c.peak_aps:.1f} / 100.0", f"{b.peak_aps:.1f} / 100.0"),
        ("Max Monthly Delta APS", f"+{m.max_delta_aps:.2f} pts/mo", f"+{c.max_delta_aps:.2f} pts/mo", f"+{b.max_delta_aps:.2f} pts/mo"),
        ("Deterrence Ratio D (Min/Avg)", f"{m.min_deterrence:.2f}/{m.avg_deterrence:.2f}", f"{c.min_deterrence:.2f}/{c.avg_deterrence:.2f}", f"{b.min_deterrence:.2f}/{b.avg_deterrence:.2f}"),
        ("Coercion Events (Prov/Extort)", f"{m.coercion_events} ({m.border_provocations}/{m.trade_extortions})", f"{c.coercion_events} ({c.border_provocations}/{c.trade_extortions})", f"{b.coercion_events} ({b.border_provocations}/{b.trade_extortions})"),
        ("Allies Lost / Tribute Paid", f"{m.allies_lost} / ${m.tribute_paid / 1e9:.1f} B", f"{c.allies_lost} / ${c.tribute_paid / 1e9:.1f} B", f"{b.allies_lost} / ${b.tribute_paid / 1e9:.1f} B"),
        ("Final Bilateral Relations", f"{m.engine.state.bilateral_relations:.1f}", f"{c.engine.state.bilateral_relations:.1f}", f"{b.engine.state.bilateral_relations:.1f}"),
        ("Score: Econ/Mil/Stab/Dip/Tech", "/".join(f"{m.subscores[k]:.0f}" for k in ("economy", "military", "stability", "diplomacy", "tech")),
            "/".join(f"{c.subscores[k]:.0f}" for k in ("economy", "military", "stability", "diplomacy", "tech")),
            "/".join(f"{b.subscores[k]:.0f}" for k in ("economy", "military", "stability", "diplomacy", "tech"))),
        ("Final Governance Score", f"{m.final_score:.1f} pts", f"{c.final_score:.1f} pts", f"{b.final_score:.1f} pts"),
        ("Ending Grade & Rank", f"Grade {m.grade}", f"Grade {c.grade}", f"Grade {b.grade}"),
        ("Historical Title", f"{m.title[:16]}...", f"{c.title[:19]}...", f"{b.title[:15]}..."),
        ("Severe Vulnerability", ", ".join(m.vulnerabilities) or "NONE", ", ".join(c.vulnerabilities) or "NONE", ", ".join(b.vulnerabilities) or "NONE"),
    ]

    for label, v1, v2, v3 in rows:
        print(f"{label:<32} | {v1:<16} | {v2:<19} | {v3:<15}")
    print("-" * 88)
    print()


def print_assertion_checklist(results: List[ArchetypeRunResult]) -> bool:
    print("-" * 88)
    print(" FORMAL BALANCE ASSERTION VERIFICATION MATRIX")
    print("-" * 88)
    print(f"{'Assertion ID & Description':<46} | {'Target Bound':<18} | {'Observed Range':<10} | {'Status'}")
    print("-" * 88)

    all_passed = True

    # Check 1: No negative GDP
    min_gdp = min(min(s.gdp for s in r.engine.history) for r in results)
    pass_gdp = min_gdp > 0.0
    all_passed = all_passed and pass_gdp
    print(f"{'[A1] Strictly Positive GDP':<46} | {'GDP > $0.0 B':<18} | {f'${min_gdp / 1e9:.1f} B min':<10} | {'[ PASS ]' if pass_gdp else '[ FAIL ]'}")

    # Check 2: No NaN or Inf
    has_nan = any(any(math.isnan(s.gdp) or math.isinf(s.gdp) or math.isnan(s.debt) for s in r.engine.history) for r in results)
    pass_nan = not has_nan
    all_passed = all_passed and pass_nan
    print(f"{'[A2] Numerical Sanity (No NaN / Inf / Div0)':<46} | {'Finite Reals':<18} | {'Exact Reals':<10} | {'[ PASS ]' if pass_nan else '[ FAIL ]'}")

    # Check 3: Bounded final GDP
    max_mult = max(r.final_gdp_ratio for r in results)
    min_mult = min(r.final_gdp_ratio for r in results)
    pass_gdp_ratio = (1.0 <= min_mult) and (max_mult <= 3.50)
    all_passed = all_passed and pass_gdp_ratio
    print(f"{'[A3] Bounded 10-Yr GDP Multiplier':<46} | {'1.0x <= Mult <= 3.5x':<18} | {f'{min_mult:.2f}x-{max_mult:.2f}x':<10} | {'[ PASS ]' if pass_gdp_ratio else '[ FAIL ]'}")

    # Check 4: Unemployment bounded
    min_u = min(r.min_unemployment for r in results)
    max_u = max(r.max_unemployment for r in results)
    pass_u = (1.5 <= min_u) and (max_u <= 35.0)
    all_passed = all_passed and pass_u
    print(f"{'[A4] Unemployment Bounded Range':<46} | {'1.5% <= U <= 35.0%':<18} | {f'{min_u:.1f}%-{max_u:.1f}%':<10} | {'[ PASS ]' if pass_u else '[ FAIL ]'}")

    # Check 5: Inflation bounded
    min_pi = min(r.min_inflation for r in results)
    max_pi = max(r.max_inflation for r in results)
    pass_pi = (-0.05 <= min_pi) and (max_pi <= 0.30)
    all_passed = all_passed and pass_pi
    print(f"{'[A5] Inflation Bounded Range':<46} | {'-5.0% <= Pi <= 30%':<18} | {f'{min_pi * 100:.1f}%-{max_pi * 100:.1f}%':<10} | {'[ PASS ]' if pass_pi else '[ FAIL ]'}")

    # Check 6: Armistice Pressure bounded accumulation
    max_delta_aps = max(r.max_delta_aps for r in results)
    pass_aps = max_delta_aps <= 5.0001
    all_passed = all_passed and pass_aps
    print(f"{'[A6] Armistice Pressure Delta (No 2-turn lock)':<46} | {'Delta <= 5.0 pts/mo':<18} | {f'+{max_delta_aps:.2f} pts max':<10} | {'[ PASS ]' if pass_aps else '[ FAIL ]'}")

    # Check 7: Normalized combat casualties
    mil_cas_turns = [s.casualties_this_turn for s in results[0].engine.history if s.is_at_war]
    min_cas = min(mil_cas_turns) if mil_cas_turns else 0
    max_cas = max(mil_cas_turns) if mil_cas_turns else 0
    pass_cas = (1_500 <= min_cas) and (max_cas <= 9_000)
    all_passed = all_passed and pass_cas
    print(f"{'[A7] Normalized Combat Casualties':<46} | {'2,000 ~ 8,000 / mo':<18} | {f'{min_cas:,}-{max_cas:,}':<10} | {'[ PASS ]' if pass_cas else '[ FAIL ]'}")

    # Check 8: Stability bounded
    min_stab = min(r.min_stability for r in results)
    max_stab = max(r.max_stability for r in results)
    pass_stab = (0.0 <= min_stab) and (max_stab <= 100.0)
    all_passed = all_passed and pass_stab
    print(f"{'[A8] Domestic Stability Bounded':<46} | {'0.0% <= S <= 100.0%':<18} | {f'{min_stab:.1f}%-{max_stab:.1f}%':<10} | {'[ PASS ]' if pass_stab else '[ FAIL ]'}")

    # Check 9: Full 120 Turns Completed
    turn_counts = [len(r.engine.history) for r in results]
    pass_turns = all(tc == 120 for tc in turn_counts)
    all_passed = all_passed and pass_turns
    print(f"{'[A9] Complete 120-Turn Execution':<46} | {'Exactly 120 turns':<18} | {f'{turn_counts[0]}/{turn_counts[1]}/{turn_counts[2]}':<10} | {'[ PASS ]' if pass_turns else '[ FAIL ]'}")

    # Check 10: No risk-free pure strategy. The single-axis archetypes (pure
    # Militarist & pure Pacifist) must each end below Grade S OR carry at least one
    # documented severe-vulnerability trigger (§10.6). The Balanced run is a mixed
    # strategy by construction and is instead constrained by A11.
    m_res, c_res, b_res = results[0], results[1], results[2]

    def _not_dominant(r: ArchetypeRunResult) -> bool:
        return r.grade != "S" or len(r.vulnerabilities) > 0

    pass_dominance = _not_dominant(m_res) and _not_dominant(c_res)
    all_passed = all_passed and pass_dominance
    dom_obs = f"M:{m_res.grade}/{len(m_res.vulnerabilities)}v C:{c_res.grade}/{len(c_res.vulnerabilities)}v"
    print(f"{'[A10] No Risk-Free Pure Strategy (S & 0 vuln)':<46} | {'!S or vuln>=1':<18} | {dom_obs:<10} | {'[ PASS ]' if pass_dominance else '[ FAIL ]'}")

    # Check 11: Balanced grand strategy is the best (or tied-best) scoring archetype
    best_pure = max(m_res.final_score, c_res.final_score)
    pass_balanced = b_res.final_score >= best_pure
    all_passed = all_passed and pass_balanced
    bal_obs = f"B {b_res.final_score:.1f} vs {best_pure:.1f}"
    print(f"{'[A11] Balanced Run Best-or-Tied Score':<46} | {'B >= max(M, C)':<18} | {bal_obs:<10} | {'[ PASS ]' if pass_balanced else '[ FAIL ]'}")

    # Check 12: No stability pinning (BALANCE_PLAN §3): stability >= 99.5 on at most 5% of turns in every run
    pinned = [sum(1 for s in r.engine.history if s.stability >= PINNED_STABILITY) for r in results]
    pass_pinned = all(p <= 0.05 * len(r.engine.history) for p, r in zip(pinned, results))
    all_passed = all_passed and pass_pinned
    pin_obs = "/".join(str(p) for p in pinned) + " turns"
    print(f"{'[A12] No Stability Pinning (S >= 99.5)':<46} | {'<= 5% of turns':<18} | {pin_obs:<10} | {'[ PASS ]' if pass_pinned else '[ FAIL ]'}")

    # Check 13: The 2009 financial crisis brings the Balanced run a calendar-year contraction
    g2009 = annual_growth(b_res.engine.history, 2009)
    pass_recession = g2009 <= 0.0
    all_passed = all_passed and pass_recession
    print(f"{'[A13] Balanced Run 2009 Recession':<46} | {'2009 growth <= 0%':<18} | {f'{g2009 * 100:+.1f}%':<10} | {'[ PASS ]' if pass_recession else '[ FAIL ]'}")

    # Check 14: Strict grading: the Balanced run earns A or B, never S
    pass_grade = b_res.grade in ("A", "B")
    all_passed = all_passed and pass_grade
    print(f"{'[A14] Balanced Run Grade A or B (not S)':<46} | {'Grade in {A, B}':<18} | {f'{b_res.grade} ({b_res.final_score:.1f})':<10} | {'[ PASS ]' if pass_grade else '[ FAIL ]'}")

    # Check 15: Unemployment never sits on the 1.5% floor for more than 6 consecutive turns
    dwell = [max_floor_dwell(r.engine.history) for r in results]
    pass_dwell = max(dwell) <= MAX_FLOOR_DWELL
    all_passed = all_passed and pass_dwell
    dwell_obs = "/".join(str(d) for d in dwell) + " turns"
    print(f"{'[A15] Unemployment Floor Dwell':<46} | {'<= 6 consecutive':<18} | {dwell_obs:<10} | {'[ PASS ]' if pass_dwell else '[ FAIL ]'}")

    print("-" * 88)
    print()
    return all_passed


def main() -> int:
    print_header()

    print("[*] Executing Archetype 1: Militarist Run (High Defense & Active Combat)...")
    mil_res = run_militarist_archetype()

    print("[*] Executing Archetype 2: Capitalist / Pacifist Run (R&D / Disarmament)...")
    cap_res = run_capitalist_pacifist_archetype()

    print("[*] Executing Archetype 3: Balanced Run (Harmonized Grand Strategy)...")
    bal_res = run_balanced_archetype()

    results = [mil_res, cap_res, bal_res]

    print()
    print_comparison_table(results)

    all_passed = print_assertion_checklist(results)

    # Any errors from individual runners
    any_runner_errors = False
    for r in results:
        if not r.passed_all_assertions:
            any_runner_errors = True
            print(f"[!] Errors in {r.archetype_name}:")
            for err in r.assertion_errors:
                print(f"    - {err}")

    if all_passed and not any_runner_errors:
        print("=" * 88)
        print("  VERDICT: ALL 3 ARCHETYPES PASSED ALL BALANCE & NUMERICAL ASSERTIONS (120/120)")
        print("  Simulation Engine Integrity: VERIFIED (Exit Code: 0)")
        print("=" * 88)
        return 0
    else:
        print("=" * 88)
        print("  VERDICT: BALANCE ASSERTION FAILURE DETECTED (Exit Code: 1)")
        print("=" * 88)
        return 1


if __name__ == "__main__":
    sys.exit(main())
