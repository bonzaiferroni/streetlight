# Compose Messengers

Long bounty. `Toaster`, `ToasterHost` and `MessageBox` for compose, sharing their model with the web.

## Shape

- `MessageStore` (one per place a message shows) and `Toaster` (a service) are shared models, used by both ships.
- `MessageBox` shows a `Tap<UIMessage?>`. `ToasterHost`, in `AppScaffold`'s overlay, shows the toaster's messages bottom left, starting above the dock, a new one pushing older ones up.
- A message reads as one in either place: a background by type, an icon by type, `Working` with an animated loader.
- A toast fades after its time, is dismissed by a click, and holds while hovered. An error stays longer.

## Steps

1. Shared model: `Toaster` to common, dismiss and hold.
2. `MessageBox` composable.
3. `ToasterHost` in `AppScaffold`'s overlay, above the bottom inset.
4. Koin: `Toaster` single.
5. Docs.
6. Compile.

## Questions

1. **Home of the shared model.** `:model` already has `api(project(":koala"))`, so compose already reaches `koala.model.MessageStore`; I said otherwise. Only `Toaster` (web jsMain) needs a common home. It holds nothing of Streetlight's. *Recommend: `Toaster` to `koala.model` beside `MessageStore`; `MessageStore` stays.*
2. **Distinct from a button.** Web's message box rounds a unit, less than a button. *Recommend: rounded as a card, with the type's icon at the start and a stripe of the type's color down the start edge, over the type's tinted background. The icon and stripe say "message" without leaning on the corners.*
3. **Web's review gremlin.** Web's location review shows `editor.messages`, so post errors in `postMessage` go unseen. *Recommend: leave it for a web pass; this bounty is compose.*
4. **Icons.** *Recommend: `Info` for info, `CircleCheck` for success, `AlertTriangle` for errors, `Loader.animated` for working.*

## Decisions

- Q1: `Toaster` moved to `koala.model` beside `MessageStore`; `MessageStore` stays.
- Q2: No stripe; the type's background, and the web's one-unit rounding (`MessageRadiusUnits`), not a card's.
- Q3: Logged in `docs/bounty/web-gremlins.md`.
- Q4: `Info`, `CircleCheck`, `AlertTriangle`, `Loader.animated`.
- `Toaster` holds `Toast`s, a message with an id, so two toasts of one text are told apart for dismiss and hold. Web's `wireToaster` reads `toastsState`.
- An error toast stays 20 seconds, others 10. A held toast fades its full time once released.
- Compose's `Toaster` runs on `MainScope()`.
- `KoalaColors` gains `errorBg`, `successBg` and `primaryCardBg`, the web's `--error-bg`, `--success-bg` and `--primary-card-bg`.

## Progress

1. 🍻 `Toaster` to `koala.model`, with `Toast`, `dismiss`, `hold`, `release`.
2. 🍻 `MessageBox`, `MessageCard`.
3. 🍻 `ToasterHost` in the overlay.
4. 🍻 Koin `Toaster` single.
5. 🍻 Docs.
6. 🍻 Compiles (`:compose:compileKotlinJvm`, `:web:compileKotlinJs`).

## Next

- 🍻 `LocationScout`'s messages to a `MessageStore` and the `Toaster`, as the web's; `LocationEditor` to `messages`. Review shows both the editor's and the post's messages.
- 🍻 `UserCreator` and `AccountEditor` on `MessageStore`s; `FormSubmit` takes a store, as the web's `formSubmit` takes a messenger. `UserCreator.generateUsername` reports to the `Toaster`, as the web's.
