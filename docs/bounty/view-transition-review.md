# View Transition Review

Go through every use of view transitions and make sure each is shipshape: needed, scoped right, and sound whether or not the browser scopes it.

## At hand

- `Document.viewTransition(types, scope)` scopes to `scope` where the browser has `Element.startViewTransition` (Chrome 147+), otherwise the whole document. Firefox and Safari don't scope yet; code and CSS must hold either way.
- Bookkeeping is per scope; a document transition waiting or under way is joined by every scope.
- `activeTransition(type)` matches the root or the scope element, so its selectors must name what moves as a descendant of the scope.
- Firefox before 161 and Safari drop `backdrop-filter` (the dialog's blur) from a document transition's snapshot.

## Usages

| Caller | Scope | Note |
|---|---|---|
| `flowBlock` | document | a view may fly elements outside the block; carries routes |
| `transitionRoot` (`interopUtilities`) | document | root switches |
| `initTransTabs` | tabs container | |
| `wizardCard` | card | |
| `itemsBlock` | block's parent | CSS names the block under the type |
| `orderColumn` | column's parent | as above |
| `flowModifier(viewTransition = true)`, `flowIsDisplayed` | element's parent | check whether any still want one |

## To check

1. Each usage still earns its transition (`flowVisibility` lost its own; it hid with `visibility`, so there was nothing to animate but a fade).
2. Any flight that leaves its scope: in a scoped browser it would no longer animate across the page.
3. `contain: layout` on a scope while it animates: anything positioned against an outer box inside it.
4. Concurrent scopes with the same fixed `view-transition-name` (`wizard-*`), say two wizards at once.
5. Try each in Chrome (scoped) and Firefox (document).
- The sign-in dialog uses `lazyTabs`, which has no view transition; it exists for that reason (dialogs). Consider whether scoping lets dialogs use transitioned tabs again.
