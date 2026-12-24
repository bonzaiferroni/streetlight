# Keyboard Reorder

Let a user reorder items without a pointer. Today the only way to move an item of an `orderColumn` is to drag its grip.

## At hand

* `OrderHandle.grip` in `koala/.../dom/layout/orderColumn.kt` starts a move on `POINTER_DOWN` alone. Escape is the only key a move knows.
* The grips are `icon`s, so plain `div`s: the tracks in `musicEditor.kt` and the captures in `mixFocus.kt`. They cannot take focus, and a screen reader may ignore their "Move" label, since a `div` has no role to name.

## Plan

* The grip becomes a real button, which takes focus, and a screen reader reads its label. The label names the item, as "Move Melody", since a page has many grips.
* With a grip in focus, the up and down arrows move the item one place and write the new order. Focus stays on the grip as its element moves.
* A live region, `aria-live="polite"`, tells the item's new place, as "Melody, 2 of 5".

## Questions

1. Do the arrows move the item at once, or does Space pick it up first, the arrows move it, Space drop it and Escape put it back? Recommendation: at once, since it is simpler and the opposite arrow undoes it.
2. Does moving a block in `layoutBuilder.kt` need the same? It moves by buttons, "Move block" and then a place to put it, so it may already work from the keyboard. Check it along the way.
