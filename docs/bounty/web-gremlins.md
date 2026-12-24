# Web Gremlins

Gremlins found in the web client while working elsewhere, kept until a web pass takes them.

- **`EventScout.kt`**: `queryEvents` is never filled, so the event search's selector lists nothing and an event already on Streetlight cannot be chosen.
- **`EventEditor.kt`**: the original source's label and url live in `EventEditorState`, not the edit, and nothing moves them into it, so what the star types under "Original Source" is dropped on save.
