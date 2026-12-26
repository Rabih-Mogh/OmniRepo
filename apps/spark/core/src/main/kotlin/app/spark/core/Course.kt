package app.spark.core

/**
 * A path: one thing the learner asked to learn, laid out as lessons that build on each
 * other. It is planned once, as titles and aims, and its lessons are then written a part
 * at a time, in order. [wish] is what was asked for, in the learner's words; [written] is
 * how many of its [parts] have been written so far. A path with no parts stands for a wish
 * that is a single question and needs no path: it is remembered so it isn't planned again.
 */
data class Course(val id: String, val wish: String, val title: String, val parts: List<Part>, val written: Int = 0) {

    /** One lesson of the path: what it is called, and what the learner will understand after it. */
    data class Part(val title: String, val aim: String)

    /** The part to write next, counted from 1, or null when every part is written. */
    val next: Int? get() = (written + 1).takeIf { it <= parts.size }

    /** A part of a path that is to be written today, with the titles and summaries of the parts before it. */
    data class Turn(val course: Course, val part: Int, val earlier: List<String>)

    companion object {
        /** The fewest and the most lessons a path has. */
        const val FEWEST = 4
        const val MOST = 10

        /** What is planned for a wish, read from a model's [answer]. */
        class Plan(val title: String, val parts: List<Part>)

        /**
         * The plan in [answer], whatever was put around its JSON. Null when it isn't one:
         * unreadable, too short or too long to be a path, or with a part that has no title
         * or aim. A plan with no parts at all is a real answer: the wish needs no path.
         */
        fun read(answer: String): Plan? {
            val from = answer.indexOf('{')
            val to = answer.lastIndexOf('}')
            if (from < 0 || to < from) return null
            val root = try {
                Json.read(answer.substring(from, to + 1)) as? Map<*, *>
            } catch (_: Json.Malformed) {
                null
            } ?: return null
            val listed = root["parts"] as? List<*> ?: return null
            if (listed.isEmpty()) return Plan("", emptyList())
            val parts = listed.map { item ->
                val part = item as? Map<*, *>
                val title = line(part?.get("title"), 60)
                val aim = line(part?.get("aim"), 160)
                if (title.isEmpty() || aim.isEmpty()) return null
                Part(title, aim)
            }
            val title = line(root["title"], 60)
            if (title.isEmpty() || parts.size !in FEWEST..MOST) return null
            return Plan(title, parts)
        }

        /** An id for the path called [title], planned on [day] (a date like 2026-12-25): the day, then the title's words. */
        fun id(title: String, day: String): String {
            val words = title.lowercase().replace(Regex("[^a-z0-9]+"), "-").trim('-').take(28).trim('-')
            return "$day-${words.ifEmpty { "path" }}"
        }

        /**
         * Whose turn it is today: up to [most] paths, each with its next part. Only the
         * paths of things still on the list of [wishes] go on, the one furthest behind
         * first, so that no path is left waiting while another races ahead.
         */
        fun turns(courses: List<Course>, wishes: List<String>, most: Int): List<Course> =
            courses.filter { course -> course.next != null && wishes.any { it.equals(course.wish, ignoreCase = true) } }
                .sortedBy { it.written }
                .take(most)

        private fun line(value: Any?, max: Int): String = (value as? String)?.replace(Regex("\\s+"), " ")?.trim()?.take(max).orEmpty()
    }
}
