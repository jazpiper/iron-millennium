package com.ironmillennium.core.engine.tech

/**
 * Statically compiled catalog of all 44 canonical technology nodes in Iron Millennium.
 *
 * Tier 1 (Turns 1~36, 2000-2002): 12 nodes (3 MIL, 3 IT, 3 MAT, 3 AERO)
 * Tier 2 (Turns 37~72, 2003-2005): 12 nodes (3 MIL, 3 IT, 3 MAT, 3 AERO)
 * Tier 3 (Turns 73~104, 2006-2008): 12 nodes (3 MIL, 3 IT, 3 MAT, 3 AERO)
 * Tier 4 (Turns 105~120, 2008-2009): 8 nodes (2 MIL, 2 IT, 2 MAT, 2 AERO)
 */
object TechCatalog {

    val ALL_NODES: Map<String, TechNode> = listOf(
        // =========================================================================
        // 1. Military Weaponry & Doctrine (MIL) - 11 Nodes
        // =========================================================================
        TechNode(
            id = "tech_mil_t1_jdam",
            discipline = Discipline.MIL,
            tier = TechTier.TIER_1,
            nameKo = "JDAM 정밀유도폭탄",
            nameEn = "Joint Direct Attack Munition",
            description = "재래식 자유낙하 폭탄에 GPS/INS 유도 키트를 장착한 저비용 전천후 정밀타격 무기 체계",
            prerequisites = emptyList(),
            costs = TechCosts(moneyUsd = 2_000_000_000L, electronics = 10),
            baseDurationMonths = 5,
            modifiers = TechModifiers(
                supplyLevelBonus = 5,
                airSuperiorityBonus = 0.05,
                specialActionFlags = listOf("UNLOCK_PRECISION_AIR_STRIKE", "COLLATERAL_DAMAGE_REDUCTION_70")
            )
        ),
        TechNode(
            id = "tech_mil_t1_c4i_tactical",
            discipline = Discipline.MIL,
            tier = TechTier.TIER_1,
            nameKo = "전술 C4I 연동망",
            nameEn = "Tactical C4I Network",
            description = "연대/대대급 부대 간 전술 단말기를 통해 아군 위치와 표적을 실시간 공유하는 디지털 지휘망",
            prerequisites = emptyList(),
            costs = TechCosts(moneyUsd = 2_500_000_000L, electronics = 12),
            baseDurationMonths = 6,
            modifiers = TechModifiers(
                combatEfficiencyBonus = 0.10,
                stabilityDelta = 2,
                specialActionFlags = listOf("SURPRISE_ENGAGEMENT_REDUCTION_50")
            )
        ),
        TechNode(
            id = "tech_mil_t1_specops",
            discipline = Discipline.MIL,
            tier = TechTier.TIER_1,
            nameKo = "대테러 특수작전 교리",
            nameEn = "Counter-Terrorism & Asymmetric Warfare Doctrine",
            description = "소규모 고가치 표적 무력화, 인질 구출 및 적 심장부 정밀 타격을 전담하는 특수교리",
            prerequisites = emptyList(),
            costs = TechCosts(moneyUsd = 1_500_000_000L, politicalPower = 25),
            baseDurationMonths = 4,
            modifiers = TechModifiers(
                combatEfficiencyBonus = 0.05,
                specialActionFlags = listOf("SPECIAL_FORCES_BONUS_30", "UNLOCK_TARGET_DECAPITATION")
            )
        ),
        TechNode(
            id = "tech_mil_t2_aps_armor",
            discipline = Discipline.MIL,
            tier = TechTier.TIER_2,
            nameKo = "능동방어체계 (APS)",
            nameEn = "Active Protection Systems",
            description = "대전차 미사일 및 RPG 접근을 마이크로 요격탄으로 요격하는 하드킬 방호 시스템",
            prerequisites = listOf("tech_mat_t1_composite_armor", "tech_aero_t1_aegis_bmd"),
            costs = TechCosts(moneyUsd = 5_500_000_000L, electronics = 20, steel = 30),
            baseDurationMonths = 10,
            modifiers = TechModifiers(
                armorDefenseBonus = 0.35,
                supplyLevelBonus = 5,
                specialActionFlags = listOf("ATGM_AMBUSH_DEFENSE_60")
            )
        ),
        TechNode(
            id = "tech_mil_t2_standoff_cruise",
            discipline = Discipline.MIL,
            tier = TechTier.TIER_2,
            nameKo = "장거리 정밀순항미사일 체계",
            nameEn = "Stand-off Precision Cruise Missiles",
            description = "지형 대조 유도와 GPS로 1,000km 이상 원거리 고가치 표적을 타격하는 순항미사일",
            prerequisites = listOf("tech_mil_t1_jdam"),
            costs = TechCosts(moneyUsd = 6_000_000_000L, electronics = 22),
            baseDurationMonths = 11,
            modifiers = TechModifiers(
                deterrencePowerBonus = 15.0,
                specialActionFlags = listOf("STANDOFF_RANGE_1000KM", "PREEMPTIVE_RADAR_NEUTRALIZATION")
            )
        ),
        TechNode(
            id = "tech_mil_t2_urban_doctrine",
            discipline = Discipline.MIL,
            tier = TechTier.TIER_2,
            nameKo = "현대 시가전 및 비정규전 교리",
            nameEn = "Modern Urban Combat & MOUT Doctrine",
            description = "이라크·체첸 교훈을 반영한 도심지 제병협동 시가전, 소부대 드론 수색 및 방호 교리",
            prerequisites = listOf("tech_mil_t1_specops"),
            costs = TechCosts(moneyUsd = 3_500_000_000L, politicalPower = 40),
            baseDurationMonths = 8,
            modifiers = TechModifiers(
                combatEfficiencyBonus = 0.08,
                publicOpinionDelta = 2,
                specialActionFlags = listOf("URBAN_COMBAT_PENALTY_REDUCED_40", "CASUALTY_RESISTANCE_20")
            )
        ),
        TechNode(
            id = "tech_mil_t3_armed_drone_swarm",
            discipline = Discipline.MIL,
            tier = TechTier.TIER_3,
            nameKo = "무장 드론 스웜 전술",
            nameEn = "Tactical Armed Drone Swarms",
            description = "소형 무장 무인기 편대가 집단 네트워킹을 통해 적 방공망을 포화 공격하는 전술",
            prerequisites = listOf("tech_aero_t1_recon_uav", "tech_it_t2_4g_lte"),
            costs = TechCosts(moneyUsd = 12_000_000_000L, electronics = 35),
            baseDurationMonths = 14,
            modifiers = TechModifiers(
                combatEfficiencyBonus = 0.20,
                airSuperiorityBonus = 0.15,
                specialActionFlags = listOf("ASYMMETRIC_STRIKE_40", "UNLOCK_SWARM_STRIKE")
            )
        ),
        TechNode(
            id = "tech_mil_t3_high_power_laser",
            discipline = Discipline.MIL,
            tier = TechTier.TIER_3,
            nameKo = "고출력 지향성에너지 방어체계",
            nameEn = "DEW High-Power Laser Defense",
            description = "고출력 레이저 빔을 연속 조사하여 적 로켓, 포탄 및 드론을 공중 파괴하는 방호 체계",
            prerequisites = listOf("tech_mil_t2_aps_armor", "tech_mat_t3_pulse_supercap"),
            costs = TechCosts(moneyUsd = 14_000_000_000L, electronics = 35, rareEarth = 40),
            baseDurationMonths = 15,
            modifiers = TechModifiers(
                armorDefenseBonus = 0.20,
                deterrencePowerBonus = 10.0,
                specialActionFlags = listOf("AIR_BASE_DEFENSE_50", "MISSILE_RAID_NULLIFY_40")
            )
        ),
        TechNode(
            id = "tech_mil_t3_hypersonic_concept",
            discipline = Discipline.MIL,
            tier = TechTier.TIER_3,
            nameKo = "극초음속 활공체 공력 연구",
            nameEn = "Hypersonic Glide Concepts",
            description = "마하 5 이상 고속 비행 환경에서 공력 가열을 견디고 양력을 발생하는 웨이브라이더 기초 연구",
            prerequisites = listOf("tech_mat_t2_high_temp_alloy", "tech_aero_t2_stealth_airframe"),
            costs = TechCosts(moneyUsd = 15_000_000_000L, electronics = 30, rareEarth = 35),
            baseDurationMonths = 16,
            modifiers = TechModifiers(
                deterrencePowerBonus = 15.0,
                specialActionFlags = listOf("SUPERPOWER_PRESTIGE_15", "PREREQ_HYPERSONIC")
            )
        ),
        TechNode(
            id = "tech_mil_t4_theater_ai_net",
            discipline = Discipline.MIL,
            tier = TechTier.TIER_4,
            nameKo = "전구급 AI 지휘의사결정망",
            nameEn = "Theater AI Tactical Decision Network",
            description = "위성, 드론, 감청 데이터를 통합하여 최적 교전 방책을 밀리초 단위로 추천하는 전구 지휘망",
            prerequisites = listOf("tech_it_t3_battlefield_ai", "tech_aero_t3_automated_c4isr"),
            costs = TechCosts(moneyUsd = 28_000_000_000L, electronics = 60, rareEarth = 45),
            baseDurationMonths = 20,
            modifiers = TechModifiers(
                combatEfficiencyBonus = 0.30,
                cyberCapacityDelta = 1,
                specialActionFlags = listOf("PREDICT_ENEMY_PLANS", "OPPOSITION_STRENGTH_REDUCTION_15")
            )
        ),
        TechNode(
            id = "tech_mil_t4_railgun_proto",
            discipline = Discipline.MIL,
            tier = TechTier.TIER_4,
            nameKo = "전자기 레일건 프로토타입",
            nameEn = "Electromagnetic Railgun & HVP",
            description = "전자기력으로 초고속 탄도체를 투사하여 200km 밖 표적을 파괴하는 레일건 함포 체계",
            prerequisites = listOf("tech_mat_t3_pulse_supercap", "tech_mil_t3_high_power_laser"),
            costs = TechCosts(moneyUsd = 25_000_000_000L, electronics = 55, steel = 60),
            baseDurationMonths = 22,
            modifiers = TechModifiers(
                combatEfficiencyBonus = 0.25,
                deterrencePowerBonus = 20.0,
                specialActionFlags = listOf("NAVY_FIREPOWER_40", "COASTAL_BOMBARDMENT_60")
            )
        ),

        // =========================================================================
        // 2. IT / Cyber / AI (IT) - 11 Nodes
        // =========================================================================
        TechNode(
            id = "tech_it_t1_3g_mobile",
            discipline = Discipline.IT,
            tier = TechTier.TIER_1,
            nameKo = "3G 이동통신 및 패킷망",
            nameEn = "Early 3G & WCDMA/CDMA2000",
            description = "음성을 넘어 모바일 무선 인터넷 패킷 전송을 지원하는 3세대 국가 통신망 표준화",
            prerequisites = emptyList(),
            costs = TechCosts(moneyUsd = 2_000_000_000L, electronics = 10),
            baseDurationMonths = 5,
            modifiers = TechModifiers(
                gdpGrowthBonus = 0.004,
                publicOpinionDelta = 3,
                monthlyElectronicsDelta = 5
            )
        ),
        TechNode(
            id = "tech_it_t1_gigabit_fiber",
            discipline = Discipline.IT,
            tier = TechTier.TIER_1,
            nameKo = "국가 초고속 광통신망",
            nameEn = "National Gigabit Optical Fiber",
            description = "전국 거점과 행정망, 군사시설을 기가비트급 광섬유망으로 연결하는 초고속 인프라",
            prerequisites = emptyList(),
            costs = TechCosts(moneyUsd = 2_500_000_000L, electronics = 12),
            baseDurationMonths = 6,
            modifiers = TechModifiers(
                gdpGrowthBonus = 0.006,
                stabilityDelta = 3,
                monthlyTradeBalanceBonus = 500_000_000L
            )
        ),
        TechNode(
            id = "tech_it_t1_cluster_supercomp",
            discipline = Discipline.IT,
            tier = TechTier.TIER_1,
            nameKo = "클러스터 병렬 슈퍼컴퓨팅",
            nameEn = "Beowulf Linux Cluster Supercomp",
            description = "상용 서버 클러스터링을 통한 병렬 연산 체계. 암호분석 및 시뮬레이션용",
            prerequisites = emptyList(),
            costs = TechCosts(moneyUsd = 1_800_000_000L, electronics = 15),
            baseDurationMonths = 5,
            modifiers = TechModifiers(
                techResearchSpeedBonus = 0.05,
                intelligenceTierDelta = 1
            )
        ),
        TechNode(
            id = "tech_it_t2_4g_lte",
            discipline = Discipline.IT,
            tier = TechTier.TIER_2,
            nameKo = "4G 광대역 무선망 및 스마트 그리드",
            nameEn = "4G WiMAX & Early LTE",
            description = "OFDM 기반 초고속 대용량 모바일 데이터망 및 국방 전력망 스마트 그리드",
            prerequisites = listOf("tech_it_t1_3g_mobile", "tech_it_t1_gigabit_fiber"),
            costs = TechCosts(moneyUsd = 6_000_000_000L, electronics = 20),
            baseDurationMonths = 10,
            modifiers = TechModifiers(
                gdpGrowthBonus = 0.008,
                monthlyTradeBalanceBonus = 1_200_000_000L,
                stabilityDelta = 4
            )
        ),
        TechNode(
            id = "tech_it_t2_cyber_command",
            discipline = Discipline.IT,
            tier = TechTier.TIER_2,
            nameKo = "국가 사이버 사령부 교리",
            nameEn = "National Cyber Command & Warfare",
            description = "통합 전산망을 방어하고 적국 주요 기간통신망을 마비시키는 독립 사이버전 사령부 창설",
            prerequisites = listOf("tech_it_t1_gigabit_fiber"),
            costs = TechCosts(moneyUsd = 4_500_000_000L, electronics = 18, politicalPower = 50),
            baseDurationMonths = 9,
            modifiers = TechModifiers(
                cyberCapacityDelta = 1,
                unlocksResearchSlot = true,
                specialActionFlags = listOf("UNLOCK_RESEARCH_SLOT_2", "DDOS_ROOTKIT_OP")
            )
        ),
        TechNode(
            id = "tech_it_t2_data_grid",
            discipline = Discipline.IT,
            tier = TechTier.TIER_2,
            nameKo = "분산 컴퓨팅 및 데이터 그리드",
            nameEn = "Distributed Grid Computing & SAN",
            description = "분산된 서버 연산력과 스토리지를 단일 가상 컴퓨터로 묶는 국방 데이터 그리드",
            prerequisites = listOf("tech_it_t1_cluster_supercomp"),
            costs = TechCosts(moneyUsd = 5_000_000_000L, electronics = 20),
            baseDurationMonths = 9,
            modifiers = TechModifiers(
                techResearchSpeedBonus = 0.08,
                specialActionFlags = listOf("READINESS_REVEAL_30")
            )
        ),
        TechNode(
            id = "tech_it_t3_cloud_soc",
            discipline = Discipline.IT,
            tier = TechTier.TIER_3,
            nameKo = "국방 클라우드 & 보안관제",
            nameEn = "Defense Cloud & Automated SOC",
            description = "군사 기밀 데이터와 군수를 통합하는 프라이빗 클라우드 및 24시간 실시간 능동 관제 센터",
            prerequisites = listOf("tech_it_t2_cyber_command", "tech_it_t2_data_grid"),
            costs = TechCosts(moneyUsd = 11_000_000_000L, electronics = 35),
            baseDurationMonths = 13,
            modifiers = TechModifiers(
                cyberCapacityDelta = 1,
                gdpGrowthBonus = 0.005,
                unlocksResearchSlot = true,
                specialActionFlags = listOf("UNLOCK_RESEARCH_SLOT_3", "NULLIFY_CYBER_80")
            )
        ),
        TechNode(
            id = "tech_it_t3_battlefield_ai",
            discipline = Discipline.IT,
            tier = TechTier.TIER_3,
            nameKo = "전장 빅데이터 AI 융합",
            nameEn = "Battlefield Data Fusion & AI",
            description = "레이더, 위성, 감청 이종 데이터를 머신러닝 모델로 실시간 분석하는 빅데이터 융합체계",
            prerequisites = listOf("tech_it_t2_data_grid"),
            costs = TechCosts(moneyUsd = 13_500_000_000L, electronics = 40),
            baseDurationMonths = 15,
            modifiers = TechModifiers(
                combatEfficiencyBonus = 0.15,
                intelligenceTierDelta = 1,
                specialActionFlags = listOf("AIR_RECON_EFFICIENCY_40")
            )
        ),
        TechNode(
            id = "tech_it_t3_scADA_cyberweapon",
            discipline = Discipline.IT,
            tier = TechTier.TIER_3,
            nameKo = "기간시설 타격 사이버 무기",
            nameEn = "SCADA Cyber Weaponry",
            description = "격리된 적성국 원자력 농축 시설 및 전력망을 내부 침투로 물리적 파괴하는 고도화 악성코드",
            prerequisites = listOf("tech_it_t2_cyber_command"),
            costs = TechCosts(moneyUsd = 12_000_000_000L, electronics = 35, politicalPower = 60),
            baseDurationMonths = 14,
            modifiers = TechModifiers(
                cyberCapacityDelta = 1,
                specialActionFlags = listOf("UNLOCK_STUXNET_OP", "CYBER_OFFENSIVE_SUCCESS_50")
            )
        ),
        TechNode(
            id = "tech_it_t4_quantum_crypto",
            discipline = Discipline.IT,
            tier = TechTier.TIER_4,
            nameKo = "양자 암호통신 프로토타입",
            nameEn = "Quantum Key Distribution - QKD",
            description = "단일 광자 얽힘을 이용하여 도청 시도가 즉각 감지되는 완벽한 군사 전략 통신망",
            prerequisites = listOf("tech_it_t3_cloud_soc"),
            costs = TechCosts(moneyUsd = 24_000_000_000L, electronics = 55, rareEarth = 40),
            baseDurationMonths = 20,
            modifiers = TechModifiers(
                cyberCapacityDelta = 2,
                stabilityDelta = 5,
                specialActionFlags = listOf("MAX_CYBER_TIER_5", "FOREIGN_SPY_DEFENSE_95")
            )
        ),
        TechNode(
            id = "tech_it_t4_autonomous_agent",
            discipline = Discipline.IT,
            tier = TechTier.TIER_4,
            nameKo = "자율 다중에이전트 지휘망",
            nameEn = "Autonomous Multi-Agent Networks",
            description = "통신 두절 및 재밍 환경에서도 무인기들이 자체 협상으로 임무를 완수하는 분산 지휘망",
            prerequisites = listOf("tech_it_t3_battlefield_ai", "tech_mil_t3_armed_drone_swarm"),
            costs = TechCosts(moneyUsd = 26_000_000_000L, electronics = 60),
            baseDurationMonths = 22,
            modifiers = TechModifiers(
                combatEfficiencyBonus = 0.20,
                specialActionFlags = listOf("EW_IMMUNITY_80", "UNMANNED_COMBAT_EFFICIENCY_40")
            )
        ),

        // =========================================================================
        // 3. Energy & Advanced Materials (MAT) - 11 Nodes
        // =========================================================================
        TechNode(
            id = "tech_mat_t1_composite_armor",
            discipline = Discipline.MAT,
            tier = TechTier.TIER_1,
            nameKo = "세라믹 복합장갑 및 티타늄 성형",
            nameEn = "Ceramic Composite Armor",
            description = "탄화규소 세라믹과 티타늄 합금을 다층 적층하여 대전차 화기의 관통력을 흡수하는 장갑",
            prerequisites = emptyList(),
            costs = TechCosts(moneyUsd = 2_200_000_000L, steel = 30, rareEarth = 15),
            baseDurationMonths = 5,
            modifiers = TechModifiers(
                armorDefenseBonus = 0.20,
                specialActionFlags = listOf("STEEL_PRODUCTIVITY_10")
            )
        ),
        TechNode(
            id = "tech_mat_t1_lithium_battery",
            discipline = Discipline.MAT,
            tier = TechTier.TIER_1,
            nameKo = "고밀도 리튬이온 전지",
            nameEn = "High-Density Li-Ion Cells",
            description = "고에너지 밀도 리튬 전지. 휴대용 군용 통신 장비 경량화 및 IT 모바일 혁신의 기초",
            prerequisites = emptyList(),
            costs = TechCosts(moneyUsd = 1_800_000_000L, electronics = 8, rareEarth = 10),
            baseDurationMonths = 4,
            modifiers = TechModifiers(
                gdpGrowthBonus = 0.003,
                specialActionFlags = listOf("OIL_CONSUMPTION_REDUCED_5")
            )
        ),
        TechNode(
            id = "tech_mat_t1_ram_coating",
            discipline = Discipline.MAT,
            tier = TechTier.TIER_1,
            nameKo = "1세대 전파흡수 도료",
            nameEn = "1st Gen RAM Coatings",
            description = "페라이트 자성 입자를 도포하여 레이더 전파를 열에너지로 흡수 변환하는 항공기 도료",
            prerequisites = emptyList(),
            costs = TechCosts(moneyUsd = 2_800_000_000L, rareEarth = 20),
            baseDurationMonths = 6,
            modifiers = TechModifiers(
                stealthFactorBonus = 0.15
            )
        ),
        TechNode(
            id = "tech_mat_t2_carbon_nanotube",
            discipline = Discipline.MAT,
            tier = TechTier.TIER_2,
            nameKo = "구조용 탄소나노튜브 및 탄소섬유",
            nameEn = "Carbon Nanotubes & CFRP",
            description = "강철보다 가볍고 강한 탄소섬유 복합재료를 항공기 및 미사일 기체에 대규모 적용",
            prerequisites = listOf("tech_mat_t1_composite_armor"),
            costs = TechCosts(moneyUsd = 5_000_000_000L, rareEarth = 25),
            baseDurationMonths = 9,
            modifiers = TechModifiers(
                monthlyTradeBalanceBonus = 800_000_000L,
                supplyLevelBonus = 5
            )
        ),
        TechNode(
            id = "tech_mat_t2_high_temp_alloy",
            discipline = Discipline.MAT,
            tier = TechTier.TIER_2,
            nameKo = "특수 내열초합금",
            nameEn = "Nickel-Base Superalloys",
            description = "제트 엔진 터빈 블레이드가 1,500도 이상 고온을 견디도록 하는 단결정 니켈 초합금",
            prerequisites = listOf("tech_mat_t1_composite_armor"),
            costs = TechCosts(moneyUsd = 5_500_000_000L, rareEarth = 30, steel = 40),
            baseDurationMonths = 10,
            modifiers = TechModifiers(
                airSuperiorityBonus = 0.10,
                specialActionFlags = listOf("PREREQ_HYPERSONIC")
            )
        ),
        TechNode(
            id = "tech_mat_t2_fuelcell_aip",
            discipline = Discipline.MAT,
            tier = TechTier.TIER_2,
            nameKo = "잠수함용 AIP 연료전지 체계",
            nameEn = "Fuel Cell AIP Submarine Propulsion",
            description = "수소-산소 무소음 연료전지를 통해 디젤 잠수함이 수 주간 잠항할 수 있게 하는 비핵 추진",
            prerequisites = listOf("tech_mat_t1_lithium_battery"),
            costs = TechCosts(moneyUsd = 6_500_000_000L, electronics = 20, rareEarth = 25),
            baseDurationMonths = 11,
            modifiers = TechModifiers(
                stealthFactorBonus = 0.20,
                specialActionFlags = listOf("SUBMARINE_STEALTH_50")
            )
        ),
        TechNode(
            id = "tech_mat_t3_graphene_synth",
            discipline = Discipline.MAT,
            tier = TechTier.TIER_3,
            nameKo = "대면적 그래핀 합성",
            nameEn = "Scalable Graphene Synthesis",
            description = "원자 1개 두께 그래핀을 롤투롤 방식으로 대량 합성하여 반도체 및 방열판에 적용",
            prerequisites = listOf("tech_mat_t2_carbon_nanotube"),
            costs = TechCosts(moneyUsd = 11_500_000_000L, rareEarth = 35, electronics = 30),
            baseDurationMonths = 13,
            modifiers = TechModifiers(
                monthlyElectronicsDelta = 15,
                gdpGrowthBonus = 0.006
            )
        ),
        TechNode(
            id = "tech_mat_t3_uhtc_ceramics",
            discipline = Discipline.MAT,
            tier = TechTier.TIER_3,
            nameKo = "초고온 세라믹스 복합재 (UHTC)",
            nameEn = "Ultra-High Temperature Ceramics",
            description = "2,000도 이상 극초음속 대기 재돌입 열차폐를 가능하게 하는 차세대 복합 방열재",
            prerequisites = listOf("tech_mat_t2_high_temp_alloy"),
            costs = TechCosts(moneyUsd = 14_000_000_000L, rareEarth = 45),
            baseDurationMonths = 15,
            modifiers = TechModifiers(
                deterrencePowerBonus = 10.0,
                specialActionFlags = listOf("PREREQ_HYPERSONIC_GLIDE", "BMD_EVASION_30")
            )
        ),
        TechNode(
            id = "tech_mat_t3_pulse_supercap",
            discipline = Discipline.MAT,
            tier = TechTier.TIER_3,
            nameKo = "고방전 펄스전원 & 슈퍼커패시터",
            nameEn = "Pulse Power & Supercapacitors",
            description = "메가와트급 전기에너지를 밀리초 단위로 방출할 수 있는 대용량 펄스 파워팩",
            prerequisites = listOf("tech_mat_t1_lithium_battery"),
            costs = TechCosts(moneyUsd = 12_500_000_000L, electronics = 35, rareEarth = 30),
            baseDurationMonths = 14,
            modifiers = TechModifiers(
                specialActionFlags = listOf("PREREQ_LASER_RAILGUN", "UNEMPLOYMENT_REDUCED_03")
            )
        ),
        TechNode(
            id = "tech_mat_t4_spintronics",
            discipline = Discipline.MAT,
            tier = TechTier.TIER_4,
            nameKo = "스핀트로닉스 신소자",
            nameEn = "Spintronics & Post-Silicon",
            description = "전자의 자기 스핀을 정보처리에 활용하여 실리콘 반도체의 한계를 돌파하는 양자 트랜지스터",
            prerequisites = listOf("tech_mat_t3_graphene_synth"),
            costs = TechCosts(moneyUsd = 27_000_000_000L, electronics = 65, rareEarth = 50),
            baseDurationMonths = 21,
            modifiers = TechModifiers(
                gdpGrowthBonus = 0.012,
                monthlyTradeBalanceBonus = 3_000_000_000L,
                monthlyElectronicsDelta = 30
            )
        ),
        TechNode(
            id = "tech_mat_t4_self_heal_armor",
            discipline = Discipline.MAT,
            tier = TechTier.TIER_4,
            nameKo = "자가치유 생체모방 복합 방탄재",
            nameEn = "Self-Healing Bio-Synthetic Armor",
            description = "피탄 시 균열 부위에 중합체가 방출되어 수 분 내에 균열을 스스로 봉합하는 생체모방 장갑",
            prerequisites = listOf("tech_mat_t2_carbon_nanotube", "tech_mat_t1_composite_armor"),
            costs = TechCosts(moneyUsd = 23_000_000_000L, rareEarth = 40, steel = 50),
            baseDurationMonths = 19,
            modifiers = TechModifiers(
                armorDefenseBonus = 0.45,
                supplyLevelBonus = 5,
                specialActionFlags = listOf("FIELD_REPAIR_EFFICIENCY_50")
            )
        ),

        // =========================================================================
        // 4. Aerospace & C4ISR (AERO) - 11 Nodes
        // =========================================================================
        TechNode(
            id = "tech_aero_t1_aegis_bmd",
            discipline = Discipline.AERO,
            tier = TechTier.TIER_1,
            nameKo = "이지스 전투체계 및 초기 해상 BMD",
            nameEn = "Aegis Combat System & BMD",
            description = "위상배열 레이더와 컴퓨터 지휘망을 통해 100개 이상의 공중 표적을 동시 요격하는 함정 체계",
            prerequisites = emptyList(),
            costs = TechCosts(moneyUsd = 3_000_000_000L, electronics = 15, steel = 20),
            baseDurationMonths = 6,
            modifiers = TechModifiers(
                combatEfficiencyBonus = 0.08,
                specialActionFlags = listOf("FLEET_AIR_DEFENSE_40", "ANTI_SHIP_INTERCEPT_75")
            )
        ),
        TechNode(
            id = "tech_aero_t1_recon_uav",
            discipline = Discipline.AERO,
            tier = TechTier.TIER_1,
            nameKo = "중고도 장기체공 무인정찰기",
            nameEn = "MALE Recon UAVs - Predator",
            description = "위성 데이터 링크를 통해 24시간 이상 체공하며 고해상도 전자광학 정찰을 수행하는 UAV",
            prerequisites = emptyList(),
            costs = TechCosts(moneyUsd = 2_200_000_000L, electronics = 12),
            baseDurationMonths = 5,
            modifiers = TechModifiers(
                combatEfficiencyBonus = 0.05,
                specialActionFlags = listOf("RECON_CLARITY_35", "AMBUSH_PREVENTION_30")
            )
        ),
        TechNode(
            id = "tech_aero_t1_sar_satellite",
            discipline = Discipline.AERO,
            tier = TechTier.TIER_1,
            nameKo = "군용 SAR 레이더 정찰위성망",
            nameEn = "Synthetic Aperture Radar Sats",
            description = "구름과 야간에도 지표면을 센티미터 단위로 투시할 수 있는 우주 기반 정찰위성망",
            prerequisites = emptyList(),
            costs = TechCosts(moneyUsd = 2_800_000_000L, electronics = 14),
            baseDurationMonths = 6,
            modifiers = TechModifiers(
                intelligenceTierDelta = 1,
                specialActionFlags = listOf("REMOVE_WEATHER_COMBAT_PENALTY")
            )
        ),
        TechNode(
            id = "tech_aero_t2_stealth_airframe",
            discipline = Discipline.AERO,
            tier = TechTier.TIER_2,
            nameKo = "5세대 스텔스 기체 공력",
            nameEn = "5th Gen Stealth Airframes",
            description = "기체 형상 제어와 내부무장창을 통해 레이더 반사 면적을 극소화한 5세대 스텔스 기체",
            prerequisites = listOf("tech_mat_t1_ram_coating"),
            costs = TechCosts(moneyUsd = 8_000_000_000L, rareEarth = 30, electronics = 25),
            baseDurationMonths = 12,
            modifiers = TechModifiers(
                stealthFactorBonus = 0.60,
                airSuperiorityBonus = 0.40,
                specialActionFlags = listOf("UNLOCK_STEALTH_AIR_WING")
            )
        ),
        TechNode(
            id = "tech_aero_t2_aesa_radar",
            discipline = Discipline.AERO,
            tier = TechTier.TIER_2,
            nameKo = "능동위상배열(AESA) 레이더",
            nameEn = "AESA Fire-Control Radar",
            description = "송수신 모듈을 전자 제어하여 다수 표적을 동시 추적하고 전파 방해를 무력화하는 화력제어 레이더",
            prerequisites = listOf("tech_aero_t1_aegis_bmd"),
            costs = TechCosts(moneyUsd = 7_000_000_000L, electronics = 25, rareEarth = 25),
            baseDurationMonths = 11,
            modifiers = TechModifiers(
                airSuperiorityBonus = 0.20,
                combatEfficiencyBonus = 0.10,
                specialActionFlags = listOf("BVR_COMBAT_40", "EW_RESISTANCE_35")
            )
        ),
        TechNode(
            id = "tech_aero_t2_link16_datalink",
            discipline = Discipline.AERO,
            tier = TechTier.TIER_2,
            nameKo = "고속 전술데이터링크망",
            nameEn = "Link-16 Tactical Data Link",
            description = "조기경보기, 전투기, 함정 간 표적 정보를 지연 없이 공유하는 고속 전술 네트워크",
            prerequisites = listOf("tech_aero_t1_recon_uav", "tech_mil_t1_c4i_tactical"),
            costs = TechCosts(moneyUsd = 5_500_000_000L, electronics = 20),
            baseDurationMonths = 9,
            modifiers = TechModifiers(
                combatEfficiencyBonus = 0.15,
                specialActionFlags = listOf("JOINT_AIR_NAVAL_EFFICIENCY_25", "FRIENDLY_FIRE_0")
            )
        ),
        TechNode(
            id = "tech_aero_t3_automated_c4isr",
            discipline = Discipline.AERO,
            tier = TechTier.TIER_3,
            nameKo = "자동화 전구 C4ISR 통합 지휘체계",
            nameEn = "Automated Theater C4ISR & COP",
            description = "전 전장의 아군/적군 위치를 실시간 단일전장상황도로 동기화하는 자동화 지휘체계",
            prerequisites = listOf("tech_aero_t2_link16_datalink", "tech_it_t2_cyber_command"),
            costs = TechCosts(moneyUsd = 15_000_000_000L, electronics = 40),
            baseDurationMonths = 15,
            modifiers = TechModifiers(
                supplyLevelBonus = 10,
                combatEfficiencyBonus = 0.15,
                specialActionFlags = listOf("REACTION_TIME_40")
            )
        ),
        TechNode(
            id = "tech_aero_t3_stealth_ucav",
            discipline = Discipline.AERO,
            tier = TechTier.TIER_3,
            nameKo = "스텔스 무인전투기",
            nameEn = "Stealth UCAV - X-47B/nEUROn",
            description = "조종사 없이 적 중심 방공망을 침투하여 정밀 타격 및 정찰을 수행하는 무인 스텔스 폭격기",
            prerequisites = listOf("tech_aero_t2_stealth_airframe", "tech_aero_t1_recon_uav"),
            costs = TechCosts(moneyUsd = 16_000_000_000L, rareEarth = 40, electronics = 38),
            baseDurationMonths = 16,
            modifiers = TechModifiers(
                stealthFactorBonus = 0.30,
                airSuperiorityBonus = 0.25,
                specialActionFlags = listOf("DEEP_PENETRATION_50", "NO_PILOT_CASUALTY")
            )
        ),
        TechNode(
            id = "tech_aero_t3_asat_bmd",
            discipline = Discipline.AERO,
            tier = TechTier.TIER_3,
            nameKo = "고고도 BMD & 위성요격체계",
            nameEn = "Direct-Ascent ASAT & BMD",
            description = "탄도미사일을 성층권/저궤도에서 충돌 요격하고 적 첩보위성을 격추하는 우주 요격체계",
            prerequisites = listOf("tech_aero_t2_aesa_radar", "tech_aero_t1_aegis_bmd"),
            costs = TechCosts(moneyUsd = 17_000_000_000L, electronics = 45, rareEarth = 35),
            baseDurationMonths = 16,
            modifiers = TechModifiers(
                stabilityDelta = 6,
                deterrencePowerBonus = 10.0,
                specialActionFlags = listOf("ASAT_STRIKE", "NUCLEAR_BLACKMAIL_RESISTANCE_90")
            )
        ),
        TechNode(
            id = "tech_aero_t4_loyal_wingman",
            discipline = Discipline.AERO,
            tier = TechTier.TIER_4,
            nameKo = "6세대 유무인 협업 편대기",
            nameEn = "Loyal Wingman / CCA",
            description = "유인 스텔스기 1기가 3~4대의 AI 자율 무인 전투기를 지휘하여 센서 확장 및 무장 대리 투사를 수행",
            prerequisites = listOf("tech_aero_t3_stealth_ucav", "tech_mil_t3_armed_drone_swarm"),
            costs = TechCosts(moneyUsd = 30_000_000_000L, electronics = 65, rareEarth = 50),
            baseDurationMonths = 22,
            modifiers = TechModifiers(
                airSuperiorityBonus = 0.70,
                combatEfficiencyBonus = 0.20,
                specialActionFlags = listOf("AIR_ATTRITION_REDUCTION_80", "AIR_SUPREMACY")
            )
        ),
        TechNode(
            id = "tech_aero_t4_hypersonic_glide",
            discipline = Discipline.AERO,
            tier = TechTier.TIER_4,
            nameKo = "실전배치형 극초음속 활공체",
            nameEn = "Operational Hypersonic Glide",
            description = "마하 10 이상으로 불규칙 회피 기동하며 현존 방공망을 무력화하는 실전배치형 극초음속 활공체",
            prerequisites = listOf("tech_mil_t3_hypersonic_concept", "tech_mat_t3_uhtc_ceramics"),
            costs = TechCosts(moneyUsd = 32_000_000_000L, rareEarth = 55, electronics = 60),
            baseDurationMonths = 24,
            modifiers = TechModifiers(
                deterrencePowerBonus = 25.0,
                specialActionFlags = listOf("STRATEGIC_STRIKE_UNSTOPPABLE", "SUPERPOWER_PROJECTION_25")
            )
        )
    ).associateBy { it.id }

    init {
        check(ALL_NODES.size == 44) { "TechCatalog must contain exactly 44 nodes, found ${ALL_NODES.size}" }
    }

    fun getNode(id: String): TechNode {
        return ALL_NODES[id] ?: throw NoSuchElementException("Tech node not found in catalog: $id")
    }

    fun getNodesByTier(tier: TechTier): List<TechNode> {
        return ALL_NODES.values.filter { it.tier == tier }
    }

    fun getNodesByDiscipline(discipline: Discipline): List<TechNode> {
        return ALL_NODES.values.filter { it.discipline == discipline }
    }
}
