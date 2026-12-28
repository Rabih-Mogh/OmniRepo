package app.rakaat.core

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class PostureTest {
    private fun body(key: Key, facing: Int = 1) = Mannequin.pose(key, facing).body()!!
    private val stance = Stance.of(body(Mannequin.standing))!!

    @Test
    fun `each position is told from the others, facing either way`() {
        for (facing in listOf(1, -1)) {
            val stance = Stance.of(body(Mannequin.standing, facing))!!
            assertEquals(Posture.STANDING, body(Mannequin.standing, facing).posture(stance))
            assertEquals(Posture.BOWING, body(Mannequin.ruku(), facing).posture(stance))
            assertEquals(Posture.PROSTRATING, body(Mannequin.sujud, facing).posture(stance))
            assertEquals(Posture.SITTING, body(Mannequin.sitting, facing).posture(stance))
        }
    }

    @Test
    fun `a poor ruku is still a ruku`() {
        assertEquals(Posture.BOWING, body(Mannequin.ruku(tilt = 40f)).posture(stance))
        assertEquals(Posture.BOWING, body(Mannequin.ruku(tilt = -30f)).posture(stance))
        assertEquals(Posture.BOWING, body(Mannequin.ruku(bend = 50f)).posture(stance))
    }

    @Test
    fun `halfway between two positions is neither`() {
        val leaning = Mannequin.standing.toward(Mannequin.ruku(), 0.35f)
        assertEquals(Posture.MOVING, body(leaning).posture(stance))
        val rising = Mannequin.sujud.toward(Mannequin.sitting, 0.4f)
        assertEquals(Posture.MOVING, body(rising).posture(stance))
    }

    @Test
    fun `the back, the knees, the head and the hands are measured`() {
        val good = body(Mannequin.ruku())
        assertEquals(90f, good.lean, 1f)
        assertEquals(180f, good.knee180!!, 1f)
        assertEquals(0f, good.headDrop!!, 1f)
        assertTrue(good.reach!! < 0.2f)

        assertEquals(60f, body(Mannequin.ruku(tilt = 30f)).lean, 1f)
        assertEquals(140f, body(Mannequin.ruku(bend = 40f)).knee180!!, 1f)
        assertEquals(50f, body(Mannequin.ruku(head = 50f)).headDrop!!, 1f)
        assertEquals(-50f, body(Mannequin.ruku(head = -50f)).headDrop!!, 1f)
        // The same facing left.
        assertEquals(50f, body(Mannequin.ruku(head = 50f), facing = -1).headDrop!!, 1f)
        assertTrue(body(Mannequin.ruku(hands = false)).reach!! > 1f)
    }

    @Test
    fun `a joint read badly on the near side is taken from the far side`() {
        val pose = Mannequin.pose(Mannequin.standing)
        val hidden = Pose(pose.width, pose.height, pose.nose, pose.left + (Joint.WRIST to Point(0f, 0f, 0.1f)), pose.right)
        assertEquals(pose.right.getValue(Joint.WRIST), hidden.body()!!.wrist)
    }

    @Test
    fun `no body without shoulders and hips`() {
        val pose = Mannequin.pose(Mannequin.standing)
        fun unsure(side: Map<Joint, Point>) = side.mapValues { it.value.copy(sure = 0.2f) }
        assertNull(Pose(pose.width, pose.height, pose.nose, unsure(pose.left), unsure(pose.right)).body())
    }

    @Test
    fun `which way the body faces`() {
        assertEquals(1, body(Mannequin.standing, 1).facing)
        assertEquals(-1, body(Mannequin.standing, -1).facing)
    }

    @Test
    fun `counting can begin from standing side-on with room in front`() {
        assertEquals(Hint.GOOD, Mannequin.pose(Mannequin.standing).hint())
        assertEquals(Hint.GOOD, Mannequin.pose(Mannequin.standing, facing = -1).hint())
    }

    @Test
    fun `what is in the way of counting is named`() {
        assertEquals(Hint.NOBODY, null.hint())
        // Feet below the picture.
        assertEquals(Hint.CUT_OFF, Mannequin.pose(Mannequin.standing, floor = 660f).hint())
        // Head above it.
        assertEquals(Hint.CUT_OFF, Mannequin.pose(Mannequin.standing, tall = 640f).hint())
        assertEquals(Hint.TOO_FAR, Mannequin.pose(Mannequin.standing, tall = 150f).hint())
        assertEquals(Hint.NOT_STANDING, Mannequin.pose(Mannequin.ruku()).hint())
        // Facing the edge of the picture from close to it.
        assertEquals(Hint.NO_ROOM, Mannequin.pose(Mannequin.standing, feet = 330f).hint())
        // Too close behind.
        assertEquals(Hint.NO_ROOM, Mannequin.pose(Mannequin.standing, feet = 40f).hint())
    }

    @Test
    fun `only the edge stood too near is the one to move away from`() {
        // With room all round, none.
        assertTrue(Mannequin.pose(Mannequin.standing).crowded()!!.none)
        // Facing the right edge from close to it: the right, and nothing of the others.
        val ahead = Mannequin.pose(Mannequin.standing, feet = 330f).crowded()!!
        assertTrue(ahead.right > 0f)
        assertEquals(0f, ahead.left)
        assertEquals(0f, ahead.below)
        // The left edge too close behind: the left, and a narrower band than the one in front.
        val behind = Mannequin.pose(Mannequin.standing, feet = 40f).crowded()!!
        assertTrue(behind.left > 0f)
        assertEquals(0f, behind.right)
        assertTrue(behind.left < ahead.right)
        // Facing the camera with the feet at the foot of the picture: below, and neither side.
        val pose = Mannequin.seen(Mannequin.standing, Camera(90f))
        val low = Pose(pose.width, pose.body()!!.toe.y + 25f, pose.nose, pose.left, pose.right).crowded()!!
        assertTrue(low.below > 0f)
        assertEquals(0f, low.left)
        assertEquals(0f, low.right)
        assertNull(Pose(480f, 640f, Point(0f, 0f, 0f), emptyMap(), emptyMap()).crowded())
    }

    @Test
    fun `a stance needs the feet`() {
        assertNotNull(Stance.of(body(Mannequin.standing)))
        val pose = Mannequin.pose(Mannequin.standing)
        fun footless(side: Map<Joint, Point>) = side + (Joint.ANKLE to side.getValue(Joint.ANKLE).copy(sure = 0.1f))
        assertNull(Stance.of(Pose(pose.width, pose.height, pose.nose, footless(pose.left), footless(pose.right)).body()!!))
    }
}
