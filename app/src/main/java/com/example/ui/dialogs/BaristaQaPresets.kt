package com.example.ui.dialogs

internal const val QA_PROMPT_BEST_BY_VARIETY =
    "Search my entire coffee database across all saved beans and tell me what is my best coffee by variety, comparing origins, processes, tasting notes, and logged recipes."

internal const val QA_PROMPT_BREW_FOR_COFFEE_GUIDE =
    "I want to know what brew I need for a specific coffee. Guide me by asking for its origin, variety, and process, then recommend the best brew method and recipe."

internal const val QA_PROMPT_DIFF_BREW_METHODS =
    "Explain how Espresso, V60, SNAP, Chemex, Kalita Wave, AeroPress, Cold Brew, and French Press are made, their flavor/clarity/body differences, grind size, and when to choose each."

internal const val QA_PROMPT_EXPLAIN_SNAP_029 =
    "Explain the SNAP 029 pour & wait recipe and how to brew with it step by step."

internal const val QA_PROMPT_HOW_MADE_ESPRESSO =
    "How is Espresso made step by step? Explain dose, yield, time, grind, temp, and pre-infusion."

internal const val QA_PROMPT_HOW_MADE_V60 =
    "How is V60 pour-over made step by step? Explain ratio, dose, target water, grind, temp, bloom, and pour stages."

internal const val QA_PROMPT_HOW_MADE_CHEMEX =
    "How is Chemex made step by step? Explain ratio, grind, temp, filter folding, and pours."

internal const val QA_PROMPT_HOW_MADE_KALITA =
    "How is Kalita Wave made step by step? Explain ratio, grind, temp, and pulse pours."

internal const val QA_PROMPT_HOW_MADE_AEROPRESS =
    "How is AeroPress made step by step? Explain ratio, grind, temp, steep time, and plunge."

internal const val QA_PROMPT_BREW_GRIND_FROM_ESPRESSO =
    "Suggest grind sizes for Brew based on my Espresso grind sizes by learning the offset from other recipes in my database where both Espresso and Brew exist on the same coffee and grinder."

internal const val QA_PROMPT_STEP_BY_STEP =
    "Help me make a brew or espresso step by step. First ask if I'm making Brew (filter/pour-over) or Espresso and which coffee/grinder I'm using, then walk me through one step at a time."

internal const val QA_PROMPT_STEP_BY_STEP_BREW =
    "Help me make a Brew (filter/pour-over) step by step. Ask which coffee, brew method, and grinder I'm using first, then guide me one step at a time."

internal const val QA_PROMPT_STEP_BY_STEP_ESPRESSO =
    "Help me pull an Espresso shot step by step. Ask which coffee, grinder, and machine I'm using first, then guide me one step at a time."

internal const val QA_PROMPT_HOWTO_SETUP_GRINDER =
    "How do I set up my grinder in the app?"

internal const val QA_PROMPT_HOWTO_ADD_COFFEE =
    "How do I add a coffee, scan a bag with Lens, or log a recipe in the app?"

internal const val QA_PROMPT_WHERE_FIND_FEATURES =
    "Where do I find Settings, My Grinder & Machine, Timer, Community, Brew Analysis, Coffee Guide, and Encyclopedia in Coffee Log?"

internal const val QA_PROMPT_TASTE_ESPRESSO =
    "How do I determine the taste in Espresso (sour, salty, bitter, dry, astringent, or sweet spot) and what exact adjustment should I make?"

internal const val QA_PROMPT_TASTE_BREW =
    "How do I determine the taste in Brew / Filter coffee (weak, sour, bitter, astringent, muddy, or balanced) and what exact adjustment should I make?"

internal data class KnowledgeQuickChip(
    val label: String,
    val prompt: String,
    val testTag: String
)

internal val KNOWLEDGE_ROOM_QUICK_CHIPS = listOf(
    KnowledgeQuickChip("How to set up grinder", QA_PROMPT_HOWTO_SETUP_GRINDER, "chip_kr_quick_grinder"),
    KnowledgeQuickChip("Where do I find…", QA_PROMPT_WHERE_FIND_FEATURES, "chip_kr_quick_where"),
    KnowledgeQuickChip("How Espresso is made", QA_PROMPT_HOW_MADE_ESPRESSO, "chip_kr_quick_espresso"),
    KnowledgeQuickChip("How V60 is made", QA_PROMPT_HOW_MADE_V60, "chip_kr_quick_v60"),
    KnowledgeQuickChip("Taste: Espresso", QA_PROMPT_TASTE_ESPRESSO, "chip_kr_quick_taste_espresso"),
    KnowledgeQuickChip("Taste: Brew", QA_PROMPT_TASTE_BREW, "chip_kr_quick_taste_brew")
)

internal fun buildBrewForCoffeePrompt(origin: String, variety: String, process: String): String {
    val o = origin.trim()
    val v = variety.trim()
    val p = process.trim()
    if (o.isEmpty() && v.isEmpty() && p.isEmpty()) {
        return QA_PROMPT_BREW_FOR_COFFEE_GUIDE
    }
    return "What brew method and recipe should I use for a coffee with " +
        "Origin: ${o.ifEmpty { "unspecified" }}, " +
        "Variety: ${v.ifEmpty { "unspecified" }}, " +
        "Process: ${p.ifEmpty { "unspecified" }}? " +
        "Guide me with target method, dose, water, grind, temp, and pour steps."
}
