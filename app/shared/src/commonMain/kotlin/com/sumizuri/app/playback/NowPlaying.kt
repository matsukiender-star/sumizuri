package com.sumizuri.app.playback

// What the media controls of the system show while a video plays, on the lock screen, in the notices and on a headset or a car, and where their next and previous buttons go. A button with nowhere to go is left out.
class NowPlaying(
    val title: String,
    val episode: String?,
    val coverUrl: String?,
    val onNext: (() -> Unit)?,
    val onPrevious: (() -> Unit)?,
)
