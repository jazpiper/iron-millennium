# Iron Millennium: Standalone Game Balance Verification Engine (`TEST_READY.md`)

> **Verification Suite**: Standalone Deterministic Simulation & Balance Harness  
> **Script Path**: `scripts/verify_game_balance.py` (repo root relative)  
> **Engine Target**: Android Native Kotlin (`:core:engine`) & Zero-Cost Offline Mathematics  
> **Session Scope**: 120 Monthly Ticks (Turn 1: 2000.01 ~ Turn 120: 2009.12)  
> **Execution Status**: **VERIFIED — ALL 3 ARCHETYPES PASSED A1~A15 (120/120 TURNS, EXIT CODE 0, 2026-10-13)**

---

## 1. Executive Summary

In accordance with requirement **R4** of `ORIGINAL_REQUEST.md` and Milestone **M4** of `PROJECT.md`, the standalone Python verification engine `scripts/verify_game_balance.py` has been implemented and validated. Built with **zero third-party dependencies** (Python standard library only), this test harness executes 120 monthly ticks across three distinct gameplay archetypes to mathematically prove that the simulation equations remain bounded, stable, and immune to game-breaking runaway conditions (such as 20x GDP hyper-snowballing, divide-by-zero crashes, negative GDP, or 2-turn UN armistice lockouts).

---

## 2. Quick Verification Command

Run the simulation verification engine directly from the project root:

```bash
python3 scripts/verify_game_balance.py
```

`./gradlew :app:balanceReport` runs it first (Gradle task `:app:balanceOracle`); the JVM `test` task does not run it.

### Expected Output Summary
```text
========================================================================================
           IRON MILLENNIUM: STANDALONE GAME BALANCE VERIFICATION ENGINE
                     120-Turn Deterministic Simulation Suite
========================================================================================
 Engine Target:  Android Native Kotlin (:core:engine) / Offline Deterministic Math
 Session Scope:  120 Monthly Ticks (2000.01 - 2009.12)
 Standard:       Pure Python 3 Standard Library (Zero External Dependencies)
 Archetypes:     1. Militarist Run  |  2. Capitalist/Pacifist Run  |  3. Balanced Run
========================================================================================

[*] Executing Archetype 1: Militarist Run (High Defense & Active Combat)...
[*] Executing Archetype 2: Capitalist / Pacifist Run (R&D / Disarmament)...
[*] Executing Archetype 3: Balanced Run (Harmonized Grand Strategy)...

... [Summary Tables & Verification Matrix] ...

========================================================================================
  VERDICT: ALL 3 ARCHETYPES PASSED ALL BALANCE & NUMERICAL ASSERTIONS (120/120)
  Simulation Engine Integrity: VERIFIED (Exit Code: 0)
========================================================================================
```

---

## 3. Mathematical & Simulation Formulations Implemented

The verification engine implements the authoritative equations codified in `spec_miner_core/analysis.md` (§4 & §8) and `docs/SIMULATION_FORMULAS.md`:

1. **Bounded Monthly GDP Growth (§8.1)**:
   - Logistic capacity dampening prevents compounding snowballing:
     $$\text{capacity\_ratio} = \min\left(\frac{GDP_{t-1}}{GDP_{potential}}, 1.5\right)$$
     $$\text{dampening} = \max(0.2, 1.0 - 0.5 \times \max(0.0, \text{capacity\_ratio} - 0.8))$$
     $$g_{m, t} = \frac{g_{base}}{12} \times \text{dampening} + \Delta g_{R\&D} + \Delta g_{stab} + \Delta g_{trade} - \Delta g_{shock} - \Delta g_{manpower} - \Delta g_{oil\_deficit}$$
   - Clamped bounds: $[-1.5\%, +0.8\%]$ per month ($\le 10\%$ annualized ceiling).
   - $\Delta g_{R\&D} = 0.0003 \times (Tier - Tier_{start})$, $\Delta g_{stab} = 0.0015 \times (S - 69)/40$; the 2008 GFC shock is $0.012 \times$ trade exposure per month (T105~113).

2. **Okun's Law on the Growth Surprise (`docs/SIMULATION_FORMULAS.md` §2.3, BALANCE_PLAN B1)**:
   - Unemployment reacts only to the growth surprise (actual minus trend growth, the trend being the same formula without shocks) and reverts to the natural rate ($U^*$ = starting unemployment, 4.0% for the KOR reference) at 0.30/yr:
     $$\Delta U = -0.35 \times \text{Surprise}_t - 0.30 \times (U_{t-1} - U^*)$$
     $$U_t = \text{clamp}\left(U_{t-1} + \frac{\Delta U}{12.0}, 1.5\%, 35.0\%\right)$$

3. **Modified Phillips Curve Inflation**:
   - Synthesizes wage pressure, fiscal monetization (capped at 4pp), and oil shocks:
     $$\pi_t = \text{clamp}(\pi_{expected} - 0.25 \times (U_t - U^*) + \min(0.04,\ 0.15 \times \text{DeficitRatio}) + 0.04 \times \max(\theta_{oil}, \text{OilShock}), -5.0\%, 30.0\%)$$

4. **Domestic Opinion & Stability (`docs/SIMULATION_FORMULAS.md` §5)**:
   - Opinion: $\Delta PO = 0.3 \times \text{Surprise} - 0.8 \times (\pi - 2.5) - 1.0 \times (U - U^*) + \text{social} - \min(1.5, 0.5 \times warMonths) - 0.10 \times (PO - 69)$.
   - Stability: $\Delta S = 0.25 \times (PO - S) - 0.05 \times Opp + 0.35 \times \text{social}$, where the opposition stock $Opp$ decays 5%/month and takes inflows from war (+2.0/month) and the KOR summit (+15).
   - `OPINION_NEUTRAL` = 69 is the only level knob: every calm-month term is zero at default policy.

5. **Progressive Sovereign Debt & Credit Spread (§2.2)**:
   - Quadratic credit spread above 100% debt-to-GDP with emergency debt restructuring safeguards:
     $$\text{Spread}(x) = \begin{cases} 0.0 & x \le 0.60 \\ 0.03 \times (x - 0.60) & 0.60 < x \le 1.00 \\ \min\left(0.18,\ 0.012 + 0.10 \times (\min(3.0,\ x - 1.00))^2\right) & x > 1.00 \end{cases}$$

6. **Normalized Lanchester Combat & Armistice Pressure (§8.3)**:
   - Sigmoid logistics factor: $F_{supply}(S) = \frac{1}{1 + e^{-0.08(S - 45)}}$
   - Firepower exchange: $Damage_{A \to D} = 0.06 \times \frac{eff_A^{1.15}}{eff_D^{0.15} + 10.0}$
   - Normalized monthly casualties: $2,000 \sim 8,000$ men per division-scale clash (observed: $4,095 \sim 4,846$).
   - Armistice Pressure Score ($APS$): Rate capped at $\le 5.0$ pts/month, preventing 2-turn lockouts.

7. **12-Unit Military Archetype System**:
   - Full parameter inventory matching `MILITARY_AND_WARFARE.md` §2.2 (`INFANTRY_DIV`, `MECHANIZED_DIV`, `ARMORED_DIV`, `AIR_ASSAULT_BGD`, `MARINE_BGD`, `CARRIER_STRIKE_GROUP`, `SURFACE_ACTION_GROUP`, `SUBMARINE_SQUADRON`, `AIR_SUPERIORITY_WING`, `STEALTH_STRIKE_WING`, `MARITIME_PATROL_WING`, `STRATEGIC_BOMBER_WING`, `SPECIAL_FORCES_BGD`, `CYBER_OFFENSIVE_UNIT`, `BMD_AIR_DEFENSE_BGD`).

8. **4 Strategic Resources**:
   - Explicit tracking of `oil`, `steel`, `rare_earth`, and `electronics` with civilian demand, military upkeep, domestic extraction, and deficit penalties.

9. **4-Act Dynamic Geopolitical Timeline** (canonical boundaries):
   - Act 1 (T1~36, 2000.01~2002.12): Dot-com bubble burst (T6~14), 2000 Inter-Korean Summit (T6), 9/11 Shocks (T21).
   - Act 2 (T37~72, 2003.01~2005.12): Iraq War / War on Terror (T38~55), 2nd North Korean nuclear crisis (T36~48, RTI ×1.15).
   - Act 3 (T73~104, 2006.01~2008.08): Commodity Super-Spike $140 oil (T75~85), Subprime credit crunch (T85~95), Russia-Georgia War (T104).
   - Act 4 (T105~120, 2008.09~2009.12): Lehman Brothers collapse & GFC (T105~113), G20 Stimulus (T112~113), Hegemony deterrence test (T108~115, RTI ×1.20), Final Governance Scorecard (T120).

10. **External Pressure & Deterrence Model** (`docs/SIMULATION_FORMULAS.md` §10):
   - Rival Threat Index: $RTI_t = 0.9 \times CP_{T1} \times (1 + 0.008(t-1)) \times M_{crisis}(t)$
   - Deterrence ratio: $D_t = \frac{CP_t + Allies_t \times 900 \times R_t/100}{RTI_t}$
   - Coercion probability: $p_t = \min(0.35,\ 0.5 \times \max(0, 1-D_t)^{1.5})$, halved while stability is below 30 (`WORLD_AI_DIPLOMACY_INTEL.md` §9.7), drawn from a fixed-seed `random.Random(20000101)` (exactly 2 draws/turn → identical stream for all archetypes; the Kotlin engine instead seeds a fresh `(20000101, turn)` stream each turn and scales extortion to 1.5/63 of monthly GDP).
   - Events: Border provocation (stability −5, opinion −6), Trade extortion (trade −\$1.5B, GDP drag +0.2%p, tribute 0.4% GDP), Alliance abandonment (after ≥12-month gap: ally −1, relations −15).
   - Security dilemma (pure-militarism cost): $D > 1.5$ erodes relations by up to −0.5/mo.
   - Scorecard (BALANCE_PLAN B5, `engine_scorecard`, same formulas as `SimulationFormulas`): economy vs. the potential-GDP trend path and treasury/GDP, military by the share of turns with $D \ge 1$, stability by turns in the 50~85 band (penalties below 35), tech by tiers gained since the start. Grade cut-offs 900/750/600/450.

---

## 4. Automated Archetype Playthrough Results (120 Turns)

| Metric | Militarist Run | Capitalist / Pacifist Run | Balanced Run | Verification Target |
| :--- | :---: | :---: | :---: | :---: |
| **Initial GDP (USD)** | \$570.0 B | \$570.0 B | \$570.0 B | Baseline |
| **Final GDP (USD)** | \$602.4 B | \$674.3 B | \$708.6 B | Strictly Positive |
| **10-Year GDP Multiplier** | **1.06x** | **1.18x** | **1.24x** | **1.0x ~ 3.5x** |
| **Final National Debt** | \$0.0 B | \$37.8 B | \$0.0 B | Bounded |
| **Final Debt-to-GDP** | 0.0% | 5.7% | 0.0% | < 80% |
| **Treasury Reserve** | \$516.9 B | \$154.7 B | \$308.9 B | Positive |
| **Unemployment (Min/Max/End)** | 4.0% / 8.9% / 8.2% | 4.0% / 8.0% / 7.4% | 4.0% / 7.7% / 7.2% | **1.5% ~ 35.0%** |
| **Inflation (Min/Max/End)** | 1.4% / 4.3% / 1.6% | 1.5% / 4.4% / 1.6% | 1.6% / 4.5% / 1.7% | **-5.0% ~ 30.0%** |
| **Stability (Min/Max/End)** | 15.1% / 73.2% / 17.7% | 13.9% / 68.2% / 20.1% | 33.9% / 73.6% / 35.2% | **0.0% ~ 100.0%** |
| **Final Public Opinion** | 21.1% | 25.1% | 36.8% | Bounded |
| **Total Combat Casualties** | 93,359 men | 0 men | 11,552 men | Realistic Scale |
| **Monthly Clash Casualties** | **4,094 ~ 4,902 / mo** | N/A | **2,887 ~ 2,888 / mo** | **2,000 ~ 8,000 / mo** |
| **Peak Armistice Pressure** | 75.0 / 100.0 | 0.0 / 100.0 | 20.0 / 100.0 | Bounded [0, 100] |
| **Max Monthly Delta APS** | **+5.00 pts/mo** | 0.00 pts/mo | **+5.00 pts/mo** | **<= 5.0 pts/mo** |
| **Deterrence Ratio D (Min/Avg)** | 0.70 / 1.03 | **0.04 / 0.08** | 0.74 / 1.02 | §10.2 |
| **Coercion Events (Prov/Extort)** | 1 (0/1) | **41 (27/12)** | 1 (0/1) | §10.3 |
| **Allies Lost / Tribute Paid** | 0 / \$2.4 B | **2 / \$31.5 B** | 0 / \$2.8 B | §10.3 |
| **Final Bilateral Relations** | 65.0 | 35.0 | 65.0 | §10.4 |
| **Score: Econ/Mil/Stab/Dip/Tech** | 121/200/118/92/0 | 117/50/34/18/150 | 147/178/227/92/104 | §10.5 |
| **Final Governance Score** | 531.4 pts | 368.0 pts | 748.4 pts | 0 ~ 1,000 pts |
| **Ending Grade & Title** | **Grade C** (Stagnant Caretaker, 미완의 통치자) | **Grade D/F** (Disgraced Ruler, 실패한 정권) | **Grade B** (Pragmatic Guardian, 실용적 행정가) | Evaluated |
| **Severe Vulnerability** | RIOTS x10 | COERCED x41, ALLIES_LOST x2, D<0.5 120mo, RIOTS x11 | NONE | §10.6 |

Stability now rests near `OPINION_NEUTRAL` (69) instead of pinning at 100, the 2009 financial crisis produces a late trough (Balanced 2009 growth −2.3%, final stability 35.2), and the strict B5 scorecard puts the Balanced run at B rather than S.

---

## 5. Formal Balance Assertion Matrix

| Assertion ID | Description | Target Criteria | Observed Range across Runs | Test Status |
| :---: | :--- | :---: | :---: | :---: |
| **[A1]** | Strictly Positive GDP | $\text{GDP} > \$0.0\text{B}$ | \$571.8 B minimum | **PASS** |
| **[A2]** | Numerical Sanity | No `NaN`, `Inf`, or Div/0 | 100% Finite Reals | **PASS** |
| **[A3]** | Bounded 10-Yr GDP Multiplier | $1.0\text{x} \le \text{Mult} \le 3.5\text{x}$ | $1.06\text{x} \sim 1.24\text{x}$ | **PASS** |
| **[A4]** | Unemployment Bounded Range | $1.5\% \le U \le 35.0\%$ | $4.0\% \sim 8.9\%$ | **PASS** |
| **[A5]** | Inflation Bounded Range | $-5.0\% \le \pi \le 30.0\%$ | $1.4\% \sim 4.5\%$ | **PASS** |
| **[A6]** | Armistice Pressure Delta | $\Delta APS \le 5.0\text{ pts/mo}$ | $+5.00\text{ pts/mo maximum}$ | **PASS** |
| **[A7]** | Normalized Combat Casualties | $2,000 \sim 8,000\text{ men/mo}$ | $4,094 \sim 4,902\text{ men/mo}$ | **PASS** |
| **[A8]** | Societal Stability Bounded | $0.0\% \le S \le 100.0\%$ | $13.9\% \sim 73.6\%$ | **PASS** |
| **[A9]** | Complete 120-Turn Execution | Exactly 120 turns | 120 / 120 / 120 turns | **PASS** |
| **[A10]** | No Risk-Free Pure Strategy | Pure M & C: Grade ≠ S **or** ≥1 severe vulnerability | M: Grade C / 1 vuln, C: Grade D/F / 4 vulns | **PASS** |
| **[A11]** | Balanced Best-or-Tied Score | $B \ge \max(M, C)$ | 748.4 vs 531.4 | **PASS** |
| **[A12]** | No Stability Pinning | Stability ≥ 99.5 on ≤ 5% of turns, every run | 0 / 0 / 0 turns | **PASS** |
| **[A13]** | Balanced Run 2009 Recession | 2009 calendar-year growth ≤ 0% | −2.3% | **PASS** |
| **[A14]** | Balanced Run Grade A or B | Grade ∈ {A, B} (never S) | B (748.4) | **PASS** |
| **[A15]** | Unemployment Floor Dwell | ≤ 6 consecutive turns at 1.5%, every run | 0 / 0 / 0 turns | **PASS** |

A12~A15 lock the shape targets of `docs/plans/BALANCE_PLAN.md` §3 (B6). The Kotlin side locks the same targets in `BalanceCalibrationTest` (engine-only 120-turn runs for all 10 nations) and `TurnDriverTest.fullAutoPlaythroughGradesStayInTheirBalanceBands`; the full 10-nation × 5-seed measurement is `./gradlew :app:balanceReport`.

Verbatim matrix from `python3 scripts/verify_game_balance.py` (exit code 0):

```text
[A1] Strictly Positive GDP                     | GDP > $0.0 B       | $571.8 B min | [ PASS ]
[A2] Numerical Sanity (No NaN / Inf / Div0)    | Finite Reals       | Exact Reals | [ PASS ]
[A3] Bounded 10-Yr GDP Multiplier              | 1.0x <= Mult <= 3.5x | 1.06x-1.24x | [ PASS ]
[A4] Unemployment Bounded Range                | 1.5% <= U <= 35.0% | 4.0%-8.9%  | [ PASS ]
[A5] Inflation Bounded Range                   | -5.0% <= Pi <= 30% | 1.4%-4.5%  | [ PASS ]
[A6] Armistice Pressure Delta (No 2-turn lock) | Delta <= 5.0 pts/mo | +5.00 pts max | [ PASS ]
[A7] Normalized Combat Casualties              | 2,000 ~ 8,000 / mo | 4,094-4,902 | [ PASS ]
[A8] Domestic Stability Bounded                | 0.0% <= S <= 100.0% | 13.9%-73.6% | [ PASS ]
[A9] Complete 120-Turn Execution               | Exactly 120 turns  | 120/120/120 | [ PASS ]
[A10] No Risk-Free Pure Strategy (S & 0 vuln)  | !S or vuln>=1      | M:C/1v C:D/F/4v | [ PASS ]
[A11] Balanced Run Best-or-Tied Score          | B >= max(M, C)     | B 748.4 vs 531.4 | [ PASS ]
[A12] No Stability Pinning (S >= 99.5)         | <= 5% of turns     | 0/0/0 turns | [ PASS ]
[A13] Balanced Run 2009 Recession              | 2009 growth <= 0%  | -2.3%      | [ PASS ]
[A14] Balanced Run Grade A or B (not S)        | Grade in {A, B}    | B (748.4)  | [ PASS ]
[A15] Unemployment Floor Dwell                 | <= 6 consecutive   | 0/0/0 turns | [ PASS ]
```

---

## 6. Verification Conclusion

The verification test script demonstrates:
1. **No runaway compounding**: The Capitalist/Pacifist run, despite maximum R&D and infrastructure focus, is constrained by capacity dampening and the 2008 crisis to 1.18x growth over 10 years, disproving the earlier 19.3x exponential explosion defect.
2. **Warfare realism**: The Militarist run experiences genuine "Guns vs Butter" trade-offs — military expenditures, war weariness and the wartime opposition inflow drag down stability during sustained combat (min stability 15.1%, 10 riot turns), while Armistice Pressure accumulates steadily without premature 2-turn lockouts.
3. **Disarmament is no longer free**: With the §10 external-pressure model, the Pacifist run's deterrence ratio collapses to D≈0.08, triggering 41 seeded coercion events (27 border provocations, 12 trade extortions, 2 alliance abandonments, \$31.5 B tribute). It ends at Grade D/F (368.0) with four documented severe vulnerabilities.
4. **Balanced strategy reward**: The Balanced run keeps the average D near 1.0 (one trade extortion), achieves 1.24x growth with zero debt, never riots, and is the top-scoring strategy at Grade B (748.4 pts). Under the strict B5 scorecard, S is reserved for exceptional play.
5. **No pinning, real recessions**: No run spends a turn at stability ≥ 99.5 or on the 1.5% unemployment floor, and the Balanced run contracts in 2009 (A12~A15).
6. **Offline determinism**: All randomness flows from a fixed-seed `random.Random(20000101)` with a fixed number of draws per turn; repeated runs are byte-identical.
