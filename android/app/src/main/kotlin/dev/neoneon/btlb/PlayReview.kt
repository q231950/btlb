package dev.neoneon.btlb

import android.app.Activity
import com.google.android.play.core.ktx.launchReview
import com.google.android.play.core.ktx.requestReview
import com.google.android.play.core.review.ReviewManagerFactory
import kotlin.coroutines.cancellation.CancellationException

/**
 * Asks for a rating with Google Play's In-App Review, the counterpart of iOS's `requestReview`
 * (ADR 0017). Play decides whether the dialog shows; without Google Play nothing happens.
 */
suspend fun Activity.requestPlayReview() {
    try {
        val manager = ReviewManagerFactory.create(this)
        val reviewInfo = manager.requestReview()
        manager.launchReview(this, reviewInfo)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        // No Google Play, or Play said no: the rating is a nicety.
    }
}
