package app.rakaat.core

import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.EOFException
import java.io.File
import java.io.InputStream

/**
 * A recording of a count: for each of the camera's pictures its time and the joints made
 * of it, as numbers, and what was asked of the count on the way. No picture is in it.
 * Played back through the same code ([replay]), it comes out as it did on the phone, so
 * a prayer that was read wrongly can be looked into on a computer and kept as a test.
 */
object Tape {
    /** "RKT2", which a recording begins with. One that begins "RKT1" is from before the lips and the mat were read, and has neither. */
    const val MAGIC = 0x524B5432
    private const val BEFORE = 0x524B5431

    /**
     * One thing on the recording: a picture with a body, one without, or something asked.
     *
     * @param sight what else the picture showed: the lips and the mat's head end
     * @param mat the mat's corners in the picture, with [Mark.MAT]
     */
    class Frame(
        val at: Long,
        val pose: Pose? = null,
        val mark: Mark? = null,
        val taught: Taught? = null,
        val sight: Sight = Sight.NONE,
        val mat: List<Point>? = null,
    )

    /** What can be asked of a count while it is recorded. */
    enum class Mark {
        /** The four positions are to be shown. */
        TEACH,

        /** They aren't after all. */
        SKIP,

        /** The count reads carefully. Only at the start. */
        CAREFUL,

        /** The positions as they were shown before the recording began. Only at the start. */
        TAUGHT,

        /** The prayer mat was found: its four corners in the picture. */
        MAT,
    }

    fun begin(out: DataOutputStream) = out.writeInt(MAGIC)

    /** The next picture: when it was taken, what was made of it, or null when nobody was found, and what else it showed. */
    fun write(out: DataOutputStream, at: Long, pose: Pose?, sight: Sight = Sight.NONE) {
        out.writeLong(at)
        out.writeByte(if (pose == null) NOBODY else BODY)
        out.writeFloat(sight.lips ?: Float.NaN)
        out.writeFloat(sight.covered ?: Float.NaN)
        if (pose == null) return
        out.writeFloat(pose.width)
        out.writeFloat(pose.height)
        out.writeFloat(pose.lift ?: Float.NaN)
        out.writeFloat(pose.focal ?: Float.NaN)
        point(out, pose.nose)
        for (side in listOf(pose.left, pose.right)) Joint.entries.forEach { point(out, side[it] ?: Point(0f, 0f, 0f)) }
    }

    /** Something asked of the count at [at]. [taught] goes with [Mark.TAUGHT] and [mat], four corners, with [Mark.MAT]. */
    fun mark(out: DataOutputStream, at: Long, mark: Mark, taught: Taught? = null, mat: List<Point>? = null) {
        out.writeLong(at)
        out.writeByte(MARK)
        out.writeInt(mark.ordinal)
        if (mark == Mark.MAT) {
            val corners = requireNotNull(mat).also { require(it.size == 4) }
            corners.forEach {
                out.writeFloat(it.x)
                out.writeFloat(it.y)
            }
            return
        }
        if (mark != Mark.TAUGHT) return
        val shown = requireNotNull(taught)
        out.writeFloat(shown.lift ?: Float.NaN)
        for (shape in listOf(shown.standing, shown.bowing, shown.prostrating, shown.sitting)) {
            out.writeFloat(shape.hip)
            out.writeFloat(shape.shoulder)
            out.writeFloat(shape.wide ?: Float.NaN)
            out.writeFloat(shape.head ?: Float.NaN)
        }
    }

    /**
     * Everything on a recording, in order. One that stops in the middle of a picture, as
     * it does when the app is closed while recording, gives all that came before.
     */
    fun read(input: InputStream): List<Frame> {
        val data = DataInputStream(input.buffered())
        val kind = data.readInt()
        require(kind == MAGIC || kind == BEFORE) { "Not a recording of a count." }
        val frames = mutableListOf<Frame>()
        fun sight() = if (kind == BEFORE) Sight.NONE else Sight(data.readFloat().takeUnless { it.isNaN() }, data.readFloat().takeUnless { it.isNaN() })
        try {
            while (true) {
                val at = data.readLong()
                when (data.readByte().toInt()) {
                    NOBODY -> frames += Frame(at, sight = sight())
                    BODY -> {
                        val sight = sight()
                        val width = data.readFloat()
                        val height = data.readFloat()
                        val lift = data.readFloat().takeUnless { it.isNaN() }
                        val focal = data.readFloat().takeUnless { it.isNaN() }
                        val nose = point(data)
                        val left = Joint.entries.associateWith { point(data) }
                        val right = Joint.entries.associateWith { point(data) }
                        frames += Frame(at, Pose(width, height, nose, left, right, lift, focal), sight = sight)
                    }
                    MARK -> {
                        val mark = Mark.entries.getOrNull(data.readInt()) ?: break
                        if (mark == Mark.MAT) {
                            frames += Frame(at, mark = mark, mat = List(4) { Point(data.readFloat(), data.readFloat()) })
                            continue
                        }
                        val taught = if (mark != Mark.TAUGHT) null else {
                            val lift = data.readFloat().takeUnless { it.isNaN() }
                            fun shape() = Shape(
                                data.readFloat(), data.readFloat(),
                                data.readFloat().takeUnless { it.isNaN() }, data.readFloat().takeUnless { it.isNaN() },
                            )
                            Taught(shape(), shape(), shape(), shape(), lift)
                        }
                        frames += Frame(at, mark = mark, taught = taught)
                    }
                    else -> break
                }
            }
        } catch (_: EOFException) {
            // The end, or a picture cut short: what was read whole is what there is.
        }
        return frames
    }

    private fun point(out: DataOutputStream, point: Point) {
        out.writeFloat(point.x)
        out.writeFloat(point.y)
        out.writeFloat(point.sure)
        out.writeFloat(point.z)
    }

    private fun point(data: DataInputStream) = Point(data.readFloat(), data.readFloat(), data.readFloat(), data.readFloat())

    private const val NOBODY = 0
    private const val BODY = 1
    private const val MARK = 2
}

/**
 * A recording counted again.
 *
 * @param prayers what it came out as
 * @param lines what happened, in order, each with its time from the first picture
 * @param pictures how many pictures there were, and [read] how many of them had a body
 * @param ms how long the recording runs
 * @param faces how many pictures had a face the lips could be read from, and [mats] how
 *   many had the mat's head end in them to be looked at
 */
class Replay(
    val prayers: List<Followed>,
    val lines: List<String>,
    val pictures: Int,
    val read: Int,
    val ms: Long,
    val faces: Int = 0,
    val mats: Int = 0,
) {
    /** Pictures a second. */
    val rate: Float get() = if (ms > 0) pictures * 1000f / ms else 0f

    /** How many rakaat each prayer came out as. */
    val counts: List<Int> get() = prayers.map { it.rakaat.size }
}

/** Counts a recording again, as the phone did, noting each thing that changed and what the picture showed then. */
fun replay(frames: List<Tape.Frame>): Replay {
    val careful = frames.any { it.mark == Tape.Mark.CAREFUL }
    val session = Session(careful, frames.firstOrNull { it.mark == Tape.Mark.TAUGHT }?.taught)
    val lines = mutableListOf<String>()
    // Times are told from the first picture; what was asked before it is told at nought.
    val first = frames.firstOrNull { it.mark == null }?.at ?: 0L
    fun note(at: Long, what: String) {
        val ms = (at - first).coerceAtLeast(0)
        lines += "%d:%02d.%d  %s".format(ms / 60_000, ms / 1000 % 60, ms / 100 % 10, what)
    }
    if (careful) note(first, "reading carefully")
    if (session.taught != null) note(first, "the positions were shown before")

    var hint: Hint? = null
    var poised = false
    var counting = false
    var posture: Posture? = null
    var pending: Posture? = null
    var count = 0
    var takbir = false
    var ended = 0
    var step: Lesson.Step? = null
    var taught = session.taught != null
    var pictures = 0
    var read = 0
    var speaking = false
    var faces = 0
    var mats = 0

    for (frame in frames) {
        when (frame.mark) {
            Tape.Mark.TEACH -> {
                session.teach()
                note(frame.at, "asked to show the positions")
                continue
            }
            Tape.Mark.SKIP -> {
                session.skip()
                note(frame.at, "showing the positions skipped")
                continue
            }
            Tape.Mark.MAT -> {
                note(frame.at, "the mat is found: " + frame.mat.orEmpty().joinToString(" ") { "(%.0f, %.0f)".format(it.x, it.y) })
                continue
            }
            Tape.Mark.CAREFUL, Tape.Mark.TAUGHT -> continue
            null -> Unit
        }
        pictures++
        if (frame.pose != null) read++
        if (frame.sight.lips != null) faces++
        if (frame.sight.covered != null) mats++
        session.see(frame.at, frame.pose, frame.sight)
        val tracker = session.tracker
        val body = frame.pose?.upright()?.body()
        // What the picture showed, set against the stance, for whoever reads this.
        val seen = if (tracker == null || body == null) "" else with(tracker.stance) {
            "  [hips %.2f, shoulders %.2f down, %s wide, back %.0f° by depth, bow %.1f]".format(
                (ground - body.pelvis.y) / hip, body.drop(this),
                body.wider(this)?.let { "%.2f".format(it) } ?: "-", body.bend(this), body.bow(this),
            )
        }

        if (!session.counting && session.hint != hint) {
            hint = session.hint
            note(frame.at, "waiting: ${hint.name.lowercase().replace('_', ' ')}")
        }
        val closed = session.ended.size != ended
        if (session.poised != poised) {
            poised = session.poised
            if (poised) note(frame.at, if (closed) "the next prayer is waited for" else "standing ready, stance taken$seen")
        }
        val nowStep = session.lesson?.step
        if (session.teaching && nowStep != step) {
            step = nowStep
            if (nowStep != null) note(frame.at, "to show: ${nowStep.name.lowercase()}")
        }
        if ((session.taught != null) != taught) {
            taught = session.taught != null
            note(frame.at, if (taught) "the positions have been shown" else "the phone was moved: what was shown is let go")
        }
        if (session.counting != counting) {
            counting = session.counting
            if (counting) {
                posture = null
                pending = null
                count = 0
                takbir = false
                note(frame.at, "a prayer begins")
            }
        }
        if (closed) {
            ended = session.ended.size
            val last = session.ended.last()
            note(frame.at, "the prayer ends${if (last.salam) " at its salam" else ""}: ${last.rakaat.size} rakaat")
        }
        if (tracker == null || !session.counting) continue
        if ((tracker.takbirAt != null) != takbir) {
            takbir = tracker.takbirAt != null
            note(frame.at, "takbir")
        }
        if (tracker.posture != posture) {
            posture = tracker.posture
            note(frame.at, "${tracker.posture.name.lowercase()}${if (tracker.byMat) ", by the mat's head end being covered" else ""}$seen")
        }
        if (tracker.speaking != speaking) {
            speaking = tracker.speaking
            note(frame.at, if (speaking) "  lips moving" else "  lips still")
        }
        if (tracker.pending != pending) {
            pending = tracker.pending
            pending?.takeIf { it != posture }?.let { note(frame.at, "  ${it.name.lowercase()}?$seen") }
        }
        if (tracker.count != count) {
            count = tracker.count
            note(frame.at, "rakaa $count counted")
        }
    }
    val prayers = session.finish()
    val last = frames.lastOrNull { it.mark == null }?.at ?: first
    if (prayers.size > ended) note(last, "stopped: ${prayers.last().rakaat.size} rakaat in the prayer in progress")
    return Replay(prayers, lines, pictures, read, last - first, faces, mats)
}

/** Counts each recording named again and prints what happened in it. */
fun main(args: Array<String>) {
    if (args.isEmpty()) {
        println("Give the recordings to count again: ./gradlew :core:replay -Pfile=/path/to/recording.rkt")
        return
    }
    for (path in args) {
        val file = File(path)
        val played = file.inputStream().use { replay(Tape.read(it)) }
        println(file.name)
        println("%d pictures over %d s, %.1f a second, a body read in %d%% of them".format(
            played.pictures, played.ms / 1000, played.rate, if (played.pictures > 0) played.read * 100 / played.pictures else 0,
        ))
        if (played.pictures > 0) {
            println("the lips could be read in %d%% of them, and the mat's head end was looked at in %d%%".format(
                played.faces * 100 / played.pictures, played.mats * 100 / played.pictures,
            ))
        }
        played.lines.forEach(::println)
        println("came out as: ${played.counts.ifEmpty { listOf(0) }.joinToString(", ")} rakaat")
        println()
    }
}
