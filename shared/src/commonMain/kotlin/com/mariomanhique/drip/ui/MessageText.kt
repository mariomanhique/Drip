package com.mariomanhique.drip.ui

import androidx.compose.runtime.Composable
import com.mariomanhique.drip.resources.*
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

private val exact: Map<String, StringResource> = mapOf(
    "Enter your name" to Res.string.msg_enter_name,
    "Handle needs 3+ letters, numbers or _" to Res.string.msg_handle_invalid,
    "That handle is taken" to Res.string.msg_handle_taken,
    "Wrong handle or password" to Res.string.msg_wrong_credentials,
    "Not signed in" to Res.string.msg_not_signed_in,
    "Name can't be empty" to Res.string.msg_name_empty,
    "Add a caption" to Res.string.msg_add_caption,
    "Only the owner can add people" to Res.string.msg_owner_add,
    "Only the owner can remove people" to Res.string.msg_owner_remove,
    "Only the owner can delete" to Res.string.msg_owner_delete,
    "Owner cannot leave" to Res.string.msg_owner_leave,
    "Owner cannot be removed" to Res.string.msg_owner_remove_self,
    "Challenge is closed" to Res.string.msg_challenge_closed,
    "Entrants can't vote in their own challenge" to Res.string.msg_entrant_cant_vote,
    "Not a member" to Res.string.msg_not_member,
    "Too many open private challenges" to Res.string.msg_too_many_private,
    "Challenge is full" to Res.string.msg_challenge_full,
    "Challenge not found" to Res.string.msg_challenge_not_found,
    "This challenge has ended" to Res.string.msg_challenge_ended,
    "You already entered this challenge" to Res.string.msg_already_entered,
    "Outfit not found" to Res.string.msg_outfit_not_found,
    "Pick one of your own outfits" to Res.string.msg_pick_own,
    "This look is already in a showdown" to Res.string.msg_already_in_showdown,
    "Battle not found" to Res.string.msg_battle_not_found,
    "Invalid choice" to Res.string.msg_invalid_choice,
    "Already closed" to Res.string.msg_already_closed,
    "Choose a reason" to Res.string.msg_choose_reason,
    "You already reported this" to Res.string.msg_already_reported,
    "Photo upload failed" to Res.string.msg_upload_failed,
    "Create your account with email or Google" to Res.string.msg_create_with_email_google,
    "Sign in with email or Google" to Res.string.msg_sign_in_with_email_google,
    "Voting has closed" to Res.string.msg_voting_closed,
    "You can't vote in your own showdown" to Res.string.msg_vote_own,
    "You already voted" to Res.string.msg_already_voted,
    "Your account can't vote right now" to Res.string.msg_account_cant_vote,
    "New accounts can vote after 24 hours" to Res.string.msg_new_account,
    "This showdown isn't available to you" to Res.string.msg_showdown_unavailable,
    "Invalid pair" to Res.string.msg_invalid_pair,
    "This pair isn't available to you" to Res.string.msg_pair_unavailable,
    "You already judged this pair" to Res.string.msg_pair_judged,
    "Looking for an opponent — we'll match you with someone fair" to Res.string.msg_looking_opponent,
    "Thanks — our moderators will review this" to Res.string.msg_thanks_report,
    "Block updated" to Res.string.msg_block_updated,
    "Challenge wrapped, points paid out" to Res.string.msg_challenge_wrapped,
    "Profile saved" to Res.string.msg_profile_saved,
    "Fit dropped 🔥" to Res.string.msg_fit_dropped,
    "Vote locked in" to Res.string.msg_vote_locked,
    "Sign-in failed" to Res.string.msg_sign_in_failed,
    "Sign-in unavailable" to Res.string.msg_sign_in_unavailable,
    "Apple sign-in is only available on iOS" to Res.string.msg_apple_ios_only,
    "Wrong email or password" to Res.string.msg_wrong_email_password,
    "That email is already registered" to Res.string.msg_email_registered,
    "Password is too weak (6+ characters)" to Res.string.msg_password_weak,
    "Sign-in cancelled" to Res.string.msg_sign_in_cancelled,
    "Add a Google account to this device, then try again" to Res.string.msg_add_google_account,
    "Apple sign-in failed" to Res.string.msg_apple_failed,
    "Google sign-in unavailable" to Res.string.msg_google_unavailable,
    "That email address looks invalid" to Res.string.msg_email_invalid,
    "An account with this email already exists" to Res.string.msg_email_exists,
    "Password is too weak (min 6 characters)" to Res.string.msg_password_weak_min,
    "No connection, try again" to Res.string.msg_no_connection,
    "Too many attempts, try later" to Res.string.msg_too_many_attempts,
    "Something went wrong" to Res.string.msg_something_wrong,
)

private val ageRegex = Regex("""You must be (\d+) or older to use Drip""")
private val passwordRegex = Regex("""Password needs (\d+)\+ characters""")
private val dailyRegex = Regex("""Daily showdown limit reached \((\d+)\)""")
private val pledgeRegex = Regex("""Confirm the (.+) pledge to enter""")
private val unavailableRegex = Regex("""(.+) isn't available on this device""")

/** Translates the English messages produced by data/domain/viewmodels at display time; unknown text passes through. */
@Composable
fun localizeMessage(raw: String): String {
    exact[raw]?.let { return stringResource(it) }
    ageRegex.matchEntire(raw)?.let { return stringResource(Res.string.msg_min_age, it.groupValues[1].toInt()) }
    passwordRegex.matchEntire(raw)?.let { return stringResource(Res.string.msg_password_min, it.groupValues[1].toInt()) }
    dailyRegex.matchEntire(raw)?.let { return stringResource(Res.string.msg_daily_limit, it.groupValues[1].toInt()) }
    pledgeRegex.matchEntire(raw)?.let {
        val label = when (it.groupValues[1]) {
            "Budget" -> Res.string.constraint_budget
            "Thrift" -> Res.string.constraint_thrift
            "Closet only" -> Res.string.constraint_closet
            else -> null
        }?.let { r -> stringResource(r) } ?: it.groupValues[1]
        return stringResource(Res.string.msg_confirm_pledge, label)
    }
    return raw
}
