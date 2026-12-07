package com.rewardrail.offerwall

/**
 * Which wall to open this time, and how. All optional:
 *
 * ```
 * Rewardrail.showOfferwall(activity, OfferwallOptions.Builder()
 *     .placement("games")          // the wall you designed for this placement in the Wall builder
 *     .language("hi")              // else the language set for the app, else the phone's
 *     .sub(1, "spring_campaign")   // your own values, back in the reward callback as {sub1}…{sub5}
 *     .build(), listener)
 * ```
 * A placement without a wall of its own shows the app's default wall.
 */
public class OfferwallOptions private constructor(
    /** Letters, numbers, - and _ (up to 40), as named in the Wall builder. */
    public val placement: String?,
    /** A wall language code such as "en", "hi", "ta" or "pt_BR". */
    public val language: String?,
    /** sub1…sub5, each up to 100 characters. */
    public val subs: Map<String, String>,
) {
    public class Builder {
        private var placement: String? = null
        private var language: String? = null
        private val subs = sortedMapOf<String, String>()

        public fun placement(key: String?): Builder = apply {
            val k = key?.trim()?.lowercase()?.takeIf { it.isNotEmpty() }
            require(k == null || PLACEMENT.matches(k)) { "Rewardrail: a placement is letters, numbers, - and _ (up to 40), e.g. \"games\"." }
            placement = k
        }

        public fun language(code: String?): Builder = apply {
            val c = code?.trim()?.takeIf { it.isNotEmpty() }
            require(c == null || LANGUAGE.matches(c)) { "Rewardrail: a language is a code such as \"hi\" or \"pt_BR\"." }
            language = c
        }

        /** Your own value [n] (1–5); empty or null removes it. */
        public fun sub(n: Int, value: String?): Builder = apply {
            require(n in 1..5) { "Rewardrail: subs are sub1 to sub5." }
            require(value == null || value.length <= 100) { "Rewardrail: a sub value is up to 100 characters." }
            if (value.isNullOrEmpty()) subs.remove("sub$n") else subs["sub$n"] = value
        }

        public fun build(): OfferwallOptions = OfferwallOptions(placement, language, subs.toMap())
    }

    override fun toString(): String = "OfferwallOptions(placement=$placement, language=$language, subs=${subs.keys})"

    internal companion object {
        val PLACEMENT = Regex("^[a-z0-9_-]{1,40}$")
        val LANGUAGE = Regex("^[a-z]{2,3}(_[A-Z]{2})?$")
        val NONE = Builder().build()
    }
}
