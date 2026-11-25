package com.bigpapituna.sharpears.engine.cooking

/*
 * cook-find (REPORT.md section 3: "everything downloads on mobile data without asking"): a download the cook asks for asks
 * first on mobile data, once; the answer is kept as a setting, and an answer that is not given (the question dismissed) is
 * Wi-Fi only. Android-free (DataUseTest); ui/cooking/RecipeDownloads.kt asks and waits.
 */

/** What the cook said about downloads on mobile data. */
enum class DataUse {
    /** Never asked: the first download on mobile data asks. */
    UNASKED,
    /** Downloads wait for Wi-Fi (or another network that does not charge by the byte). The default once asked. */
    WIFI_ONLY,
    /** Downloads go on mobile data too. */
    MOBILE_OK;

    companion object {
        /** A kept value read back; anything else is [UNASKED]. */
        fun of(s: String?): DataUse = entries.firstOrNull { it.name == s } ?: UNASKED

        /** The question's answer: "Use mobile data" is [MOBILE_OK]; "Wait for Wi-Fi", or no answer (dismissed), [WIFI_ONLY]. */
        fun answered(mobile: Boolean?): DataUse = if (mobile == true) MOBILE_OK else WIFI_ONLY
    }
}

/** What a download does now. */
enum class DataGo { NOW, ASK, WAIT }

object DataPolicy {
    /** A download now ([online]: any network; [unmetered]: Wi-Fi or the like) under [use]. Offline it waits; on Wi-Fi it goes. */
    fun go(use: DataUse, online: Boolean, unmetered: Boolean): DataGo = when {
        !online -> DataGo.WAIT
        unmetered -> DataGo.NOW
        use == DataUse.MOBILE_OK -> DataGo.NOW
        use == DataUse.UNASKED -> DataGo.ASK
        else -> DataGo.WAIT
    }
}
