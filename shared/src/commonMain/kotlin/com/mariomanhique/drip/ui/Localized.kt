package com.mariomanhique.drip.ui

import androidx.compose.runtime.Composable
import com.mariomanhique.drip.domain.Badge
import com.mariomanhique.drip.domain.Category
import com.mariomanhique.drip.domain.Constraint
import com.mariomanhique.drip.domain.Rarity
import com.mariomanhique.drip.domain.Rules
import com.mariomanhique.drip.domain.ShareTarget
import com.mariomanhique.drip.presentation.navigation.Tab
import com.mariomanhique.drip.resources.*
import org.jetbrains.compose.resources.stringResource

@Composable
fun Category.localizedLabel(): String = stringResource(
    when (this) {
        Category.STREETWEAR -> Res.string.category_streetwear
        Category.FORMAL -> Res.string.category_formal
        Category.CASUAL -> Res.string.category_casual
        Category.MINIMALIST -> Res.string.category_minimalist
        Category.VINTAGE -> Res.string.category_vintage
        Category.ACCESSORIES -> Res.string.category_accessories
        Category.COLOUR -> Res.string.category_colour
        Category.GYM -> Res.string.category_gym
        Category.WORK -> Res.string.category_work
    },
)

@Composable
fun Constraint.localizedLabel(): String = stringResource(
    when (this) {
        Constraint.OPEN -> Res.string.constraint_open
        Constraint.BUDGET -> Res.string.constraint_budget
        Constraint.THRIFT -> Res.string.constraint_thrift
        Constraint.CLOSET -> Res.string.constraint_closet
    },
)

@Composable
fun Constraint.localizedPledge(): String = when (this) {
    Constraint.OPEN -> ""
    Constraint.BUDGET -> stringResource(Res.string.pledge_budget)
    Constraint.THRIFT -> stringResource(Res.string.pledge_thrift)
    Constraint.CLOSET -> stringResource(Res.string.pledge_closet)
}

@Composable
fun Rarity.localizedLabel(): String = stringResource(
    when (this) {
        Rarity.COMMON -> Res.string.rarity_common
        Rarity.RARE -> Res.string.rarity_rare
        Rarity.EPIC -> Res.string.rarity_epic
        Rarity.LEGENDARY -> Res.string.rarity_legendary
    },
)

@Composable
fun Badge.localizedTitle(): String = stringResource(
    when (this) {
        Badge.DEBUT -> Res.string.badge_debut
        Badge.FIRST_VICTORY -> Res.string.badge_first_victory
        Badge.STYLE_STAR -> Res.string.badge_style_star
        Badge.TRENDSETTER -> Res.string.badge_trendsetter
        Badge.ACCESSORY_MASTER -> Res.string.badge_accessory_master
        Badge.COLOUR_MASTER -> Res.string.badge_colour_master
        Badge.CHALLENGE_MASTER -> Res.string.badge_challenge_master
        Badge.WEEKLY_CHAMPION -> Res.string.badge_weekly_champion
        Badge.DRIP_CHAMPION -> Res.string.badge_drip_champion
    },
)

@Composable
fun Badge.localizedCriteria(): String = stringResource(
    when (this) {
        Badge.DEBUT -> Res.string.criteria_debut
        Badge.FIRST_VICTORY -> Res.string.criteria_first_victory
        Badge.STYLE_STAR -> Res.string.criteria_style_star
        Badge.TRENDSETTER -> Res.string.criteria_trendsetter
        Badge.ACCESSORY_MASTER -> Res.string.criteria_accessory_master
        Badge.COLOUR_MASTER -> Res.string.criteria_colour_master
        Badge.CHALLENGE_MASTER -> Res.string.criteria_challenge_master
        Badge.WEEKLY_CHAMPION -> Res.string.criteria_weekly_champion
        Badge.DRIP_CHAMPION -> Res.string.criteria_drip_champion
    },
)

@Composable
fun ShareTarget.localizedLabel(): String = stringResource(
    when (this) {
        ShareTarget.WHATSAPP -> Res.string.share_whatsapp
        ShareTarget.WHATSAPP_STATUS -> Res.string.share_whatsapp_status
        ShareTarget.FACEBOOK -> Res.string.share_facebook
        ShareTarget.INSTAGRAM_STORY -> Res.string.share_instagram_story
        ShareTarget.INSTAGRAM_FEED -> Res.string.share_instagram_feed
        ShareTarget.MORE -> Res.string.share_more
    },
)

@Composable
fun Tab.localizedLabel(): String = stringResource(
    when (this) {
        Tab.FEED -> Res.string.tab_feed
        Tab.BATTLES -> Res.string.tab_vote
        Tab.CHALLENGES -> Res.string.tab_challenges
        Tab.RANKS -> Res.string.tab_ranks
        Tab.PROFILE -> Res.string.tab_me
    },
)

@Composable
fun reportReasonLabel(reason: String): String = stringResource(
    when (reason) {
        "Spam" -> Res.string.reason_spam
        "Stolen photo" -> Res.string.reason_stolen
        "Nudity or explicit" -> Res.string.reason_nudity
        "Hate or harassment" -> Res.string.reason_hate
        "Other" -> Res.string.reason_other
        else -> return reason
    },
)

@Composable
fun localizedCommunityRules(): List<String> = listOf(
    stringResource(Res.string.rule_1),
    stringResource(Res.string.rule_2),
    stringResource(Res.string.rule_3),
    stringResource(Res.string.rule_4),
    stringResource(Res.string.rule_5),
    stringResource(Res.string.rule_6, Rules.MIN_AGE),
)
