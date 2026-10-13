# Iron Millennium: Standalone Game Balance Verification Engine (`TEST_READY.md`)

> **Verification Suite**: Standalone Deterministic Simulation & Balance Harness  
> **Script Path**: `scripts/verify_game_balance.py` (repo root relative)  
> **Engine Target**: Android Native Kotlin (`:core:engine`) & Zero-Cost Offline Mathematics  
> **Session Scope**: 120 Monthly Ticks (Turn 1: 2000.01 ~ Turn 120: 2009.12)  
> **Execution Status**: **VERIFIED — ALL 3 ARCHETYPES PASSED ALL ASSERTIONS (120/120 TURNS, EXIT CODE 0)**

---

## 1. Executive Summary

In accordance with requirement **R4** of `ORIGINAL_REQUEST.md` and Milestone **M4** of `PROJECT.md`, the standalone Python verification engine `scripts/verify_game_balance.py` has been implemented and validated. Built with **zero third-party dependencies** (Python standard library only), this test harness executes 120 monthly ticks across three distinct gameplay archetypes to mathematically prove that the simulation equations remain bounded, stable, and immune to game-breaking runaway conditions (such as 20x GDP hyper-snowballing, divide-by-zero crashes, negative GDP, or 2-turn UN armistice lockouts).

---

## 2. Quick Verification Command

Run the simulation verification engine directly from the project root:

```bash
python3 scripts/verify_game_balance.py
```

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

2. **Corrected Okun's Law (§8.2)**:
   - Fixed the inverted mean-reversion sign from $+0.05$ to $-0.05$, pulling unemployment toward the natural rate ($U^* = 3.5\%$):
     $$\Delta U = -0.35 \times (g_{ann} - g_{base}) - 0.05 \times (U_{t-1} - U^*)$$
     $$U_t = \text{clamp}\left(U_{t-1} + \frac{\Delta U}{12.0}, 1.5\%, 35.0\%\right)$$

3. **Modified Phillips Curve Inflation**:
   - Synthesizes wage pressure, fiscal monetization, and oil shocks:
     $$\pi_t = \text{clamp}(\pi_{expected} - 0.25 \times (U_t - U^*) + 0.15 \times \text{DeficitRatio} + 0.04 \times \theta_{oil} + \pi_{shock}, -5.0\%, 30.0\%)$$

4. **Progressive Sovereign Debt & Credit Spread (§2.2)**:
   - Quadratic credit spread above 100% debt-to-GDP with emergency debt restructuring safeguards:
     $$\text{Spread}(x) = \begin{cases} 0.0 & x \le 0.60 \\ 0.03 \times (x - 0.60) & 0.60 < x \le 1.00 \\ \min\left(0.18,\ 0.012 + 0.10 \times (\min(3.0,\ x - 1.00))^2\right) & x > 1.00 \end{cases}$$

5. **Normalized Lanchester Combat & Armistice Pressure (§8.3)**:
   - Sigmoid logistics factor: $F_{supply}(S) = \frac{1}{1 + e^{-0.08(S - 45)}}$
   - Firepower exchange: $Damage_{A \to D} = 0.06 \times \frac{eff_A^{1.15}}{eff_D^{0.15} + 10.0}$
   - Normalized monthly casualties: $2,000 \sim 8,000$ men per division-scale clash (observed: $4,095 \sim 4,846$).
   - Armistice Pressure Score ($APS$): Rate capped at $\le 5.0$ pts/month, preventing 2-turn lockouts.

6. **12-Unit Military Archetype System**:
   - Full parameter inventory matching `MILITARY_AND_WARFARE.md` §2.2 (`INFANTRY_DIV`, `MECHANIZED_DIV`, `ARMORED_DIV`, `AIR_ASSAULT_BGD`, `MARINE_BGD`, `CARRIER_STRIKE_GROUP`, `SURFACE_ACTION_GROUP`, `SUBMARINE_SQUADRON`, `AIR_SUPERIORITY_WING`, `STEALTH_STRIKE_WING`, `MARITIME_PATROL_WING`, `STRATEGIC_BOMBER_WING`, `SPECIAL_FORCES_BGD`, `CYBER_OFFENSIVE_UNIT`, `BMD_AIR_DEFENSE_BGD`).

7. **4 Strategic Resources**:
   - Explicit tracking of `oil`, `steel`, `rare_earth`, and `electronics` with civilian demand, military upkeep, domestic extraction, and deficit penalties.

8. **4-Act Dynamic Geopolitical Timeline** (canonical boundaries):
   - Act 1 (T1~36, 2000.01~2002.12): Dot-com bubble burst (T6~14), 2000 Inter-Korean Summit (T6), 9/11 Shocks (T21).
   - Act 2 (T37~72, 2003.01~2005.12): Iraq War / War on Terror (T38~55), 2nd North Korean nuclear crisis (T36~48, RTI ×1.15).
   - Act 3 (T73~104, 2006.01~2008.08): Commodity Super-Spike $140 oil (T75~85), Subprime credit crunch (T85~95), Russia-Georgia War (T104).
   - Act 4 (T105~120, 2008.09~2009.12): Lehman Brothers collapse & GFC (T105~113), G20 Stimulus (T112~113), Hegemony deterrence test (T108~115, RTI ×1.20), Final Governance Scorecard (T120).

9. **External Pressure & Deterrence Model** (`docs/SIMULATION_FORMULAS.md` §10):
   - Rival Threat Index: $RTI_t = 7500 \times (1 + 0.004(t-1)) \times M_{crisis}(t)$
   - Deterrence ratio: $D_t = \frac{CP_t + Allies_t \times 900 \times R_t/100}{RTI_t}$
   - Coercion probability: $p_t = \min(0.35,\ 0.5 \times \max(0, 1-D_t)^{1.5})$, drawn from a fixed-seed `random.Random(20000101)` (exactly 2 draws/turn → identical stream for all archetypes; the Kotlin engine instead seeds a fresh `(20000101, turn)` stream each turn and scales extortion to 1.5/63 of monthly GDP).
   - Events: Border provocation (stability −5, opinion −6), Trade extortion (trade −\$1.5B, GDP drag +0.2%p, tribute 0.4% GDP), Alliance abandonment (after ≥12-month gap: ally −1, relations −15).
   - Security dilemma (pure-militarism cost): $D > 1.5$ erodes relations by up to −0.5/mo.
   - Scorecard: military readiness/tech terms scaled by $\text{clamp}(\overline{D}, 0, 1)$.

---

## 4. Automated Archetype Playthrough Results (120 Turns)

| Metric | Militarist Run | Capitalist / Pacifist Run | Balanced Run | Verification Target |
| :--- | :---: | :---: | :---: | :---: |
| **Initial GDP (USD)** | \$570.0 B | \$570.0 B | \$570.0 B | Baseline |
| **Final GDP (USD)** | \$840.0 B | \$964.9 B | \$976.7 B | Strictly Positive |
| **10-Year GDP Multiplier** | **1.47x** | **1.69x** | **1.71x** | **1.0x ~ 3.5x** |
| **Final National Debt** | \$0.0 B | \$27.3 B | \$0.0 B | Bounded |
| **Final Debt-to-GDP** | 0.0% | 2.9% | 0.0% | < 80% |
| **Treasury Reserve** | \$660.2 B | \$161.0 B | \$398.0 B | Positive |
| **Unemployment (Min/Max/End)** | 2.6% / 6.1% / 6.1% | 1.5% / 4.2% / 2.3% | 1.5% / 4.2% / 2.3% | **1.5% ~ 35.0%** |
| **Inflation (Min/Max/End)** | 2.0% / 4.7% / 2.0% | 2.3% / 5.0% / 2.8% | 2.3% / 5.0% / 2.8% | **-5.0% ~ 30.0%** |
| **Stability (Min/Max/End)** | 13.2% / 100.0% / 13.2% | 63.8% / 100.0% / 82.9% | 74.1% / 100.0% / 97.8% | **0.0% ~ 100.0%** |
| **Final Public Opinion** | 9.8% | 97.1% | 100.0% | Bounded |
| **Total Combat Casualties** | 93,222 men | 0 men | 11,552 men | Realistic Scale |
| **Monthly Clash Casualties** | **4,095 ~ 4,846 / mo** | N/A | **2,887 ~ 2,889 / mo** | **2,000 ~ 8,000 / mo** |
| **Peak Armistice Pressure** | 75.0 / 100.0 | 0.0 / 100.0 | 20.0 / 100.0 | Bounded [0, 100] |
| **Max Monthly Delta APS** | **+5.00 pts/mo** | 0.00 pts/mo | **+5.00 pts/mo** | **<= 5.0 pts/mo** |
| **Deterrence Ratio D (Min/Avg)** | 1.03 / 1.35 | **0.05 / 0.10** | 1.09 / 1.34 | §10.2 |
| **Coercion Events (Prov/Extort)** | 0 (0/0) | **45 (30/13)** | 0 (0/0) | §10.3 |
| **Allies Lost / Tribute Paid** | 0 / \$0.0 B | **2 / \$41.2 B** | 0 / \$0.0 B | §10.3 |
| **Final Bilateral Relations** | 64.8 | 35.0 | 65.0 | §10.4 |
| **Score: Econ/Mil/Stab/Dip/Tech** | 247/147/0/92/50 | 250/19/216/18/150 | 250/200/240/92/150 | §10.5 |
| **Final Governance Score** | 536.9 pts | 652.5 pts | 932.8 pts | 0 ~ 1,000 pts |
| **Ending Grade & Title** | **Grade C** (Ordinary Regime) | **Grade B** (Pragmatic Leader) | **Grade S** (Immortal Founding Father) | Evaluated |
| **Severe Vulnerability** | RIOTS x7 | COERCED x45, ALLIES_LOST x2, D<0.5 120mo | NONE | §10.6 |

---

## 5. Formal Balance Assertion Matrix

| Assertion ID | Description | Target Criteria | Observed Range across Runs | Test Status |
| :---: | :--- | :---: | :---: | :---: |
| **[A1]** | Strictly Positive GDP | $\text{GDP} > \$0.0\text{B}$ | \$572.5 B minimum | **PASS** |
| **[A2]** | Numerical Sanity | No `NaN`, `Inf`, or Div/0 | 100% Finite Reals | **PASS** |
| **[A3]** | Bounded 10-Yr GDP Multiplier | $1.0\text{x} \le \text{Mult} \le 3.5\text{x}$ | $1.47\text{x} \sim 1.71\text{x}$ | **PASS** |
| **[A4]** | Unemployment Bounded Range | $1.5\% \le U \le 35.0\%$ | $1.5\% \sim 6.1\%$ | **PASS** |
| **[A5]** | Inflation Bounded Range | $-5.0\% \le \pi \le 30.0\%$ | $2.0\% \sim 5.0\%$ | **PASS** |
| **[A6]** | Armistice Pressure Delta | $\Delta APS \le 5.0\text{ pts/mo}$ | $+5.00\text{ pts/mo maximum}$ | **PASS** |
| **[A7]** | Normalized Combat Casualties | $2,000 \sim 8,000\text{ men/mo}$ | $4,095 \sim 4,846\text{ men/mo}$ | **PASS** |
| **[A8]** | Societal Stability Bounded | $0.0\% \le S \le 100.0\%$ | $13.2\% \sim 100.0\%$ | **PASS** |
| **[A9]** | Complete 120-Turn Execution | Exactly 120 turns | 120 / 120 / 120 turns | **PASS** |
| **[A10]** | No Risk-Free Pure Strategy | Pure M & C: Grade ≠ S **or** ≥1 severe vulnerability | M: Grade C / 1 vuln, C: Grade B / 3 vulns | **PASS** |
| **[A11]** | Balanced Best-or-Tied Score | $B \ge \max(M, C)$ | 932.8 vs 652.5 | **PASS** |

Verbatim matrix from `python3 scripts/verify_game_balance.py` (exit code 0; two consecutive runs produce identical stdout, md5 `a96877ba4fd0768ddb2a4dccf9afc80e`):

```text
[A1] Strictly Positive GDP                     | GDP > $0.0 B       | $572.5 B min | [ PASS ]
[A2] Numerical Sanity (No NaN / Inf / Div0)    | Finite Reals       | Exact Reals | [ PASS ]
[A3] Bounded 10-Yr GDP Multiplier              | 1.0x <= Mult <= 3.5x | 1.47x-1.71x | [ PASS ]
[A4] Unemployment Bounded Range                | 1.5% <= U <= 35.0% | 1.5%-6.1%  | [ PASS ]
[A5] Inflation Bounded Range                   | -5.0% <= Pi <= 30% | 2.0%-5.0%  | [ PASS ]
[A6] Armistice Pressure Delta (No 2-turn lock) | Delta <= 5.0 pts/mo | +5.00 pts max | [ PASS ]
[A7] Normalized Combat Casualties              | 2,000 ~ 8,000 / mo | 4,095-4,846 | [ PASS ]
[A8] Domestic Stability Bounded                | 0.0% <= S <= 100.0% | 13.2%-100.0% | [ PASS ]
[A9] Complete 120-Turn Execution               | Exactly 120 turns  | 120/120/120 | [ PASS ]
[A10] No Risk-Free Pure Strategy (S & 0 vuln)  | !S or vuln>=1      | M:C/1v C:B/3v | [ PASS ]
[A11] Balanced Run Best-or-Tied Score          | B >= max(M, C)     | B 932.8 vs 652.5 | [ PASS ]
```

---

## 6. Verification Conclusion

The verification test script demonstrates:
1. **No runaway compounding**: The Capitalist/Pacifist run, despite maximum R&D and infrastructure focus, is constrained by capacity dampening to 1.69x growth over 10 years, disproving the earlier 19.3x exponential explosion defect.
2. **Warfare realism**: The Militarist run experiences genuine "Guns vs Butter" trade-offs — military expenditures and casualties drag down stability and public opinion during sustained combat (min stability 13.2%, 7 riot turns), while Armistice Pressure accumulates steadily without premature 2-turn lockouts.
3. **Disarmament is no longer free**: With the §10 external-pressure model, the Pacifist run's deterrence ratio collapses to D≈0.10, triggering 45 seeded coercion events (30 border provocations, 13 trade extortions, 2 alliance abandonments, \$41.2 B tribute). It drops from the previous risk-free Grade S (934.6) to Grade B (652.5) with three documented severe vulnerabilities.
4. **Balanced strategy reward**: The Balanced run keeps D ≥ 1.09 throughout (zero coercion), achieves 1.71x growth, high stability, zero debt distress, and is the sole top-ranked strategy (Grade S, 932.8 pts).
5. **Offline determinism**: All randomness flows from a fixed-seed `random.Random(20000101)` with a fixed number of draws per turn; repeated runs are byte-identical.
