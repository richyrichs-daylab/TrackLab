package com.example.audiomix.data

/** Kleine Brücke: MainActivity.onStop meldet "App wird verlassen", damit offene Änderungen sofort gespeichert werden. */
object AppHooks {
    @Volatile
    var onStop: (() -> Unit)? = null
}
