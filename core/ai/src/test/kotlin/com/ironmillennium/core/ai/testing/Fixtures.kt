package com.ironmillennium.core.ai.testing

object Fixtures {

    const val VALID_REPORT_JSON: String = """{
  "world_news": "남북정상회담이 평양에서 개최되었습니다.",
  "previous_turn_evaluation": "외교적 돌파구가 마련되었습니다.",
  "active_crises": [
    {
      "id": "crisis_summit",
      "title": "대북 경협 자금 조달",
      "description": "국회 동의와 재정 마련의 딜레마",
      "category": "외교",
      "choices": [
        {"choice_id": "opt_a", "label": "예산 편성", "expected_impact": "재정 부담", "state_modifiers": {"stability_delta": 2, "money_delta": -250000000.0, "political_power_delta": -10}},
        {"choice_id": "opt_b", "label": "민간 자금", "expected_impact": "투명성 논란", "state_modifiers": {"stability_delta": -1, "money_delta": 0, "political_power_delta": 5}},
        {"choice_id": "opt_c", "label": "보류", "expected_impact": "북측 반발", "state_modifiers": {"stability_delta": 0, "money_delta": 0, "political_power_delta": 0}}
      ]
    }
  ],
  "suggested_actions": [{"category": "외교", "action_text": "실무 협의체 구성"}]
}"""

    /** Truncated output whose crisis survives regex rescue with 3 choices. */
    const val RECOVERABLE_WITH_CRISIS: String = """{
  "world_news": "유가 급등",
  "previous_turn_evaluation": "비축유 방출",
  "active_crises": [
    {
      "id": "crisis_oil",
      "title": "석유 파동",
      "description": "물류 위기",
      "category": "경제",
      "choices": [
        {"choice_id": "opt_1", "label": "배급제", "expected_impact": "불만"},
        {"choice_id": "opt_2", "label": "비축유", "expected_impact": "재고 감소"},
        {"choice_id": "opt_3", "label": "관망", "expected_impact": "물가 상승"
"""

    /** Truncated output with narrative fields only — recovered, but no crisis. */
    const val RECOVERABLE_WITHOUT_CRISIS: String = """{
  "world_news": "유가 급등",
  "previous_turn_evaluation": "비축유 방출",
  "active_crises": ["""

    const val GIBBERISH: String = "### Error 500: Model crashed on mobile chip"
}
