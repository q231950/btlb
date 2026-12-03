package dev.neoneon.btlb.core.model

import kotlin.random.Random

/**
 * The animal picture of an account, which people choose to tell their accounts apart. New
 * accounts get a random one with a matching name, for example "Reading Cat", as on iOS
 * (`AccountTemplate` in the `Accounts` package).
 *
 * These are the avatars iOS offers (`Avatar.swift` in `LibraryUI`); its chick is left out there
 * and here.
 *
 * @property id what is stored for the avatar: the image name iOS uses, for example `avatar-cat`
 */
enum class Avatar(val id: String) {
    CAT("avatar-cat"),
    DUCK("avatar-duck"),
    FOX("avatar-fox"),
    HORSE("avatar-horse"),
    LION("avatar-lion"),
    MOUSE("avatar-mouse"),
    PANDA("avatar-panda"),
    POODLE("avatar-poodle"),
    RABBIT("avatar-rabbit"),
    TIGER("avatar-tiger"),
    TURTLE("avatar-turtle"),
    WOLF("avatar-wolf"),
    ;

    companion object {

        /** The avatar of accounts without one, as on iOS */
        val DEFAULT: Avatar = CAT

        /** The avatar stored as [id], [DEFAULT] for one this version doesn't know */
        fun fromId(id: String?): Avatar = entries.firstOrNull { it.id == id } ?: DEFAULT

        /** Any avatar, as a new account gets */
        fun random(random: Random = Random.Default): Avatar = entries[random.nextInt(entries.size)]
    }
}
