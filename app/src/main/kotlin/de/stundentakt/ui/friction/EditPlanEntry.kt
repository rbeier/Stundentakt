package de.stundentakt.ui.friction

import android.content.Context
import android.content.Intent
import de.stundentakt.domain.PlanId
import de.stundentakt.ui.MainActivity

/** Wunsch, direkt den Editor eines Plans zu öffnen und das Reibungstor sofort zu starten. */
data class EditPlanRequest(val planId: PlanId)

/**
 * Einsprungpunkt für das Blockier-Overlay (FRI-07, ENF-14): führt in genau den einen Editor und
 * startet dort sofort das Tor - er verkürzt den Weg, nicht die Hürde. Der Intent ändert selbst
 * nichts; er enthält nur eine Plan-ID (PLAN-06). Der Editor (Plan 08) liest ihn mit [parse] und
 * ruft [FrictionCoordinator.guarded] auf, bevor er den Plan zur Bearbeitung freigibt.
 */
object EditPlanEntry {
    const val EXTRA_PLAN_ID = "de.stundentakt.extra.EDIT_PLAN_ID"

    fun intent(context: Context, planId: PlanId): Intent =
        Intent(context, MainActivity::class.java)
            .putExtra(EXTRA_PLAN_ID, planId.value)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)

    fun parse(intent: Intent?): EditPlanRequest? {
        val id = intent?.getLongExtra(EXTRA_PLAN_ID, 0L) ?: return null
        return if (id > 0) EditPlanRequest(PlanId(id)) else null
    }
}
