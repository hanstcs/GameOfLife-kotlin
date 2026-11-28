package gol.cli

import com.github.ajalt.mordant.input.KeyboardEvent
import com.github.ajalt.mordant.input.isCtrlC

/** Maps a key press to a [Command], or null when the key is unbound. Raw mode swallows Ctrl+C, so it is mapped here. */
fun keyMap(ev: KeyboardEvent): Command? {
    if (ev.isCtrlC) return Quit
    if (ev.ctrl || ev.alt) return null
    return when (ev.key) {
        " " -> TogglePause
        "n" -> StepOnce
        "+", "=" -> Faster
        "-" -> Slower
        "ArrowLeft", "h" -> Pan(-1, 0)
        "ArrowRight", "l" -> Pan(1, 0)
        "ArrowUp", "k" -> Pan(0, -1)
        "ArrowDown", "j" -> Pan(0, 1)
        "z" -> ZoomIn
        "Z" -> ZoomOut
        "c" -> Centre
        "r" -> Reseed
        "q" -> Quit
        else -> null
    }
}
