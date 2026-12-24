# Touch Targets

Make small icon buttons easier to press on a phone, without drawing them larger.

## At hand

* An icon is 3 units tall by default, set through `IconSize`. A unit is 0.5rem, and the root font shrinks to 87.5% below 600px, so a small icon button is 24px on a desktop and 21px on a phone.
* WCAG 2.2 asks for a target of at least 24px, or enough space around a smaller one.

## Plan

* A small icon button takes presses from half a unit beyond its edge on each side, which makes it 4 units, or 28px on a phone. Buttons one unit apart then have areas that meet and do not overlap.
* The icon is drawn by a mask on the button itself. Check that a larger area, such as a pseudo-element with a negative inset, takes presses outside the mask in each browser. If not, the button holds its icon as a child.

## Questions

1. On every screen, or only where the pointer is coarse? Recommendation: every screen, since nothing looks different.
2. Rows with a gap under one unit, such as `Gap2Px` and `Gap0`: do the areas overlap there, and which button wins?
