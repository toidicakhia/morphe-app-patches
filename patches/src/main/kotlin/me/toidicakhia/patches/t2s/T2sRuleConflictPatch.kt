package me.toidicakhia.patches.t2s

import app.morphe.patcher.extensions.InstructionExtensions.addInstructions
import app.morphe.patcher.extensions.InstructionExtensions.removeInstruction
import app.morphe.patcher.patch.*
import app.morphe.patcher.util.matchSingle
import me.toidicakhia.patches.shared.Constants.T2S_COMPATIBILITY

private const val T2S_RULE_ENGINE = "Lme/toidicakhia/extension/t2s/T2sRuleEngine;"

/**
 * Replaces the stock custom-rule dispatch loop with the single-pass
 * conflict-free engine in T2sRuleEngine. Built-in rule containers keep their
 * stock behaviour.
 */
private fun patchRuleDispatch() {
    val method = T2sRuleContainerDispatchFingerprint.matchSingle().method
    val implementation = method.implementation
        ?: throw PatchException("Ll/sx5;->l has no implementation.")
    val count = implementation.instructions.count()
    if (count == 0) {
        throw PatchException("Ll/sx5;->l has an empty implementation.")
    }
    repeat(count) { method.removeInstruction(0) }
    method.addInstructions(
        0,
        """
            invoke-static {p0, p1}, $T2S_RULE_ENGINE->applyContainer(Ljava/lang/Object;Ljava/lang/Object;)V
            return-void
        """.trimIndent(),
    )
}

@Suppress("unused")
val t2sFixRuleConflictsPatch = patch(
    name = "Fix text rule conflicts",
    description = "Resolves overlapping custom text rules in a single pass so the result no longer depends on rule order: " +
        "the most specific match wins (longer match first, literal rules before regex rules on equal spans, earlier rule breaks remaining ties), " +
        "replacements are not re-scanned and duplicate rules run once.",
    default = true,
) {
    compatibleWith(T2S_COMPATIBILITY)
    extendWith("extensions/extension.mpe")

    execute {
        patchRuleDispatch()
    }
}
