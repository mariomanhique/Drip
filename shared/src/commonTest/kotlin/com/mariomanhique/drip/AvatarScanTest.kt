package com.mariomanhique.drip

import com.mariomanhique.drip.domain.AvatarIssue
import com.mariomanhique.drip.domain.AvatarSignals
import com.mariomanhique.drip.domain.HeadBox
import com.mariomanhique.drip.domain.evaluateAvatar
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class AvatarScanTest {
    private val face = HeadBox(0.45f, 0.05f, 0.55f, 0.12f)
    private val good = AvatarSignals(faceCount = 1, face = face, faceYaw = 3f, bodyCount = 1, feetVisible = true, bodySpan = 0.85f, luma = 0.6f)

    @Test
    fun goodPhotoPasses() {
        val scan = evaluateAvatar(good)
        assertTrue(scan.issues.isEmpty())
        assertEquals(face, scan.face)
    }

    @Test
    fun emptyPhotoIsBlocking() {
        val scan = evaluateAvatar(good.copy(faceCount = 0, face = null, bodyCount = 0))
        assertEquals(listOf(AvatarIssue.NO_PERSON), scan.issues)
        assertTrue(scan.blocking)
    }

    @Test
    fun twoPeopleIsBlocking() {
        val scan = evaluateAvatar(good.copy(faceCount = 2))
        assertTrue(AvatarIssue.MULTIPLE_PEOPLE in scan.issues)
        assertTrue(scan.blocking)
    }

    @Test
    fun softIssuesCanBeOverridden() {
        val scan = evaluateAvatar(good.copy(feetVisible = false, faceYaw = 40f, luma = 0.1f))
        assertEquals(setOf(AvatarIssue.NOT_FULL_BODY, AvatarIssue.NOT_FACING_CAMERA, AvatarIssue.TOO_DARK), scan.issues.toSet())
        assertFalse(scan.blocking)
    }

    @Test
    fun backTurnedIsNotFacing() {
        val scan = evaluateAvatar(good.copy(faceCount = 0, face = null, faceYaw = null))
        assertTrue(AvatarIssue.NOT_FACING_CAMERA in scan.issues)
    }

    @Test
    fun smallFigureIsTooFar() {
        assertTrue(AvatarIssue.TOO_FAR in evaluateAvatar(good.copy(bodySpan = 0.3f)).issues)
    }
}

