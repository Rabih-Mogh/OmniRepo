package app.spark.core

/**
 * What a second look at a day's reels and lessons found: the answer of a model asked to
 * check their facts ([Prompt.CHECKER]), read into the problems it reports.
 */
object Check {

    /** Something reported about the reel or lesson with this [id]: [wrong], or only not confirmed. [what] says which claim, in a sentence. */
    data class Problem(val id: String, val wrong: Boolean, val what: String)

    /**
     * The problems in [answer], whatever was put around its JSON. Null when the answer
     * isn't one that can be read, which is not the same as an answer that reports nothing.
     * A problem with no id, no verdict it knows or nothing said is passed over.
     */
    fun read(answer: String): List<Problem>? {
        val from = answer.indexOf('{')
        val to = answer.lastIndexOf('}')
        if (from < 0 || to < from) return null
        val root = try {
            Json.read(answer.substring(from, to + 1)) as? Map<*, *>
        } catch (_: Json.Malformed) {
            null
        }
        val listed = root?.get("problems") as? List<*> ?: return null
        return listed.mapNotNull { item ->
            val problem = item as? Map<*, *> ?: return@mapNotNull null
            val id = (problem["id"] as? String)?.trim().orEmpty()
            val verdict = (problem["verdict"] as? String)?.trim()?.lowercase()
            val what = (problem["what"] as? String)?.replace(Regex("\\s+"), " ")?.trim().orEmpty()
            if (id.isEmpty() || what.isEmpty() || verdict !in listOf("wrong", "unsupported")) null else Problem(id, verdict == "wrong", what.take(300))
        }
    }
}
