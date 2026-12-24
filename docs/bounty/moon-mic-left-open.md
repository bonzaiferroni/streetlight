# Mic Left Open

Leaving a page while the browser is still asking for the microphone may leave the mic on with nothing using it.

## What happens

`AudioRecorder.start` waits on `getUserMedia`. If its scope ends during the prompt, as when the streetlighter goes to another page and then presses Allow, the stream arrives with no one to take it. `capture` was never set, so `cancel()` has nothing to release, and the browser's recording light stays on until the page is reloaded or the stream is collected.

This is from reading the code, and is not proved. To try it: press Record for the first time, go to another page with the prompt open, then press Allow and watch the recording light.

## Fix

Keep the promise, and on cancellation stop the tracks of the stream it gives:

```kotlin
val request = navigator.mediaDevices.getUserMediaAsync(constraints)
val stream = try {
    request.await()
} catch (error: CancellationException) {
    request.then { stream -> stream.getTracks().forEach { it.stop() } }
    throw error
}
```

`MediaForm`'s `recordAudio` in koala is the other caller, and wants the same look.
