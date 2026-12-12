package com.example.domain.model.playable

enum class PlayerMode {
    AUDIO,
    VIDEO;

    fun displayOrder(): Int {
        return when (this) {
            AUDIO -> 0
            VIDEO -> 1
        }
    }
}

fun PlayableItem.defaultPlayerMode(): PlayerMode {
    return PlayerMode.VIDEO
}

fun PlayableItem.supportedPlayerModes(): Set<PlayerMode> {
    return setOf(PlayerMode.VIDEO)
}
