package com.labs2077.civilization.core.models

import com.labs2077.civilization.core.values.id.UnitDefinitionId

/**
 * Ruleset przechowujący definicje rodzajów jednostek.
 */
class UnitRuleset(definitions: List<UnitDefinition>) :
    AbstractRuleset<UnitDefinitionId, UnitDefinition>(definitions, keySelector = { it.id })
