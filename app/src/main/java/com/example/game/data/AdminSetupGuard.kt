package com.example.game.data

import com.example.BuildConfig

/**
 * Guards optional first-admin bootstrap setup. When HIMILO_ADMIN_SETUP_KEY is empty or blank,
 * first-admin setup remains strictly disabled so no unauthenticated bootstrap can occur.
 */
object AdminSetupGuard {
  fun isFirstAdminSetupEnabled(setupKey: String = BuildConfig.HIMILO_ADMIN_SETUP_KEY): Boolean =
    setupKey.trim().isNotEmpty()

  fun verifyAdminSetupKey(
    candidate: String,
    configuredKey: String = BuildConfig.HIMILO_ADMIN_SETUP_KEY,
  ): Boolean {
    val expected = configuredKey.trim()
    if (expected.isEmpty()) return false
    return constantTimeEquals(expected, candidate.trim())
  }

  private fun constantTimeEquals(a: String, b: String): Boolean {
    if (a.length != b.length) return false
    var diff = 0
    for (i in a.indices) {
      diff = diff or (a[i].code xor b[i].code)
    }
    return diff == 0
  }
}
