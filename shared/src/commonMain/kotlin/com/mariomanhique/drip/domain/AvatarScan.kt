package com.mariomanhique.drip.domain

import kotlin.math.abs

/** Face box as fractions (0..1) of the upright image, top-left origin. */
data class HeadBox(val left: Float, val top: Float, val right: Float, val bottom: Float)

/** Problems that make a try-on avatar photo work badly. */
enum class AvatarIssue { NO_PERSON, MULTIPLE_PEOPLE, NOT_FULL_BODY, NOT_FACING_CAMERA, TOO_FAR, TOO_DARK }

data class AvatarScan(val issues: List<AvatarIssue>, val face: HeadBox?) {
    /** Photos with these issues can't be used at all; the rest can be kept with "Use anyway". */
    val blocking: Boolean get() = issues.any { it == AvatarIssue.NO_PERSON || it == AvatarIssue.MULTIPLE_PEOPLE }
}

/**
 * Raw measurements the platform detectors report; all positions are fractions of the image height/width.
 * [faceYaw] is in degrees (0 = looking at the camera). [bodySpan] is nose-to-lowest-ankle height. [luma] is 0..1.
 */
data class AvatarSignals(
    val faceCount: Int,
    val face: HeadBox?,
    val faceYaw: Float?,
    val bodyCount: Int,
    val feetVisible: Boolean,
    val bodySpan: Float?,
    val luma: Float?,
)

object AvatarRules {
    const val MAX_YAW = 25f
    const val MIN_BODY_SPAN = 0.5f 
    const val MIN_LUMA = 0.22f
}

/** Turns detector output into the list of issues shown to the user. Shared so both platforms judge the same way. */
fun evaluateAvatar(s: AvatarSignals): AvatarScan {
    val issues = buildList {
        if (s.faceCount == 0 && s.bodyCount == 0) {
            add(AvatarIssue.NO_PERSON)
            return@buildList
        }
        if (s.faceCount > 1 || s.bodyCount > 1) add(AvatarIssue.MULTIPLE_PEOPLE)
        if (!s.feetVisible || s.face == null && s.bodyCount == 0) add(AvatarIssue.NOT_FULL_BODY)
        if (s.faceCount == 0 || (s.faceYaw != null && abs(s.faceYaw) > AvatarRules.MAX_YAW)) add(AvatarIssue.NOT_FACING_CAMERA)
        if (s.bodySpan != null && s.feetVisible && s.bodySpan < AvatarRules.MIN_BODY_SPAN) add(AvatarIssue.TOO_FAR)
        if (s.luma != null && s.luma < AvatarRules.MIN_LUMA) add(AvatarIssue.TOO_DARK)
    }
    return AvatarScan(issues, s.face)
}

