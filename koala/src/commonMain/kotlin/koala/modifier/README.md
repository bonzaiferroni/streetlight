# Package koala.modifier

## Introduction

A `Modifier` is one change to an HTML element. `Modifier` is a sealed interface, and `ModifierSet` holds an array of nullable modifiers while being a `Modifier` itself, so a set nests inside a set.

## Dependencies

| Package | Provides |
|---|---|
| `kotlinx.css` | CSS value types |
| `kotlinx.html` | The tags modifiers apply to |
| `koala.page` | `Id` |
| `web` (Kotlin wrappers) | DOM access in `jsMain` |

## Modifier Kinds

| Type | Holds | Lands as |
|---|---|---|
| `Class` | An identifier | A class name |
| `StyleValue<T>` | A `Style<T>` and a value | A declaration in the `style` attribute |
| `AttributeValue<T>` | An `Attribute<T>` and a value | An attribute |
| `ModifierSet` | Nullable modifiers | Each member, in order |

A `when` over a `Modifier` names all four and needs no `else`. The `ModifierSet` branch recurses, because a member may itself be a set, and skips nulls.

`Class` carries the identifier alone.

`Attribute` and `Style` are descriptors; `AttributeValue` and `StyleValue` are a descriptor bound to a value. `Attribute.to(value)` and `Style.of(value)` are the factories. A `Style` is a native `Property` or a custom `Var`. A custom descriptor prefixes its own name — `data-` for an attribute, `--` for a `Var` — so call sites read `identifier` and never `name`.

Only a `Var` can be read, so anything that reads a property's value takes a `Var`. A `Var` interpolated into a stylesheet reads as its value, `var(--name)`, and `or(fallback)` reads it with a fallback. A `Property` interpolates as its name. A declaration that sets a `Var` in stylesheet text interpolates `identifier`.

Shared descriptors live as vals in the `Attribute` companion and in the `Css` object, so each identifier string is written once.

## Common Source

The common source applies modifiers while HTML is being built, on kotlinx.html receivers such as `TagConfig` and `CoreAttributeGroupFacade`, by writing into the `attributes` map.

A component takes its modifier as `mod: Modifier? = null`, applied to its base element. A component that applies a modifier to more than one element takes each further one as `fooMod: Modifier? = null`, named for the element it applies to.

`addModifiers` appends to the `class` and `style` values already on the tag rather than replacing them, so two callers modifying one tag do not erase each other.

## JS Source

The js source applies modifiers to a live element, on `web.*` receivers. `modify` and `unmodify` are the pair, `isModified` and `contains` are the queries, and `toggle` combines them. Each mutating function returns its receiver so calls chain.

`Element.style` is an inline cast to `HTMLElement`, which lets these functions take the wider `Element` receiver while reaching inline styles.

| Function | Accepts |
|---|---|
| `modify`, `unmodify`, `isModified`, `toggle`, `contains` | Any `Modifier` |
| `trigger`, `modifyAfterFrame`, `unmodifyAfterFrame` | `Class` |

The second group takes only a class because it schedules the change on a later animation frame, which exists to let a CSS transition observe the class arriving.

`isModified` asks the element; `contains` asks a modifier. Both compare a leaf by identifier and string value rather than by `==`, because a `Style` holds a lambda that defeats data-class equality. `contains` is true when every leaf of the argument is found in the receiver, so a `ModifierSet` argument is satisfied only in full, and a null member is skipped.

## Class Utilities

A utility class is a `Class` val declared in `LayoutCss.kt`, `DisplayCss.kt` or `TextCss.kt`, with its rule in the stylesheet of the same file. Declarations and rules follow the same groups, under the same comments.

## Signal Classes

A signal class is a `Class` that a component reads from its `mod` with `contains` to choose a behavior, such as `Magic` and `Transitioner` in `MagicCss.kt`. It may have no rule of its own. `Transitioner` runs a component's change inside a view transition and takes precedence over `Magic`.

## View Transitions

A name joins every view transition on the page, and a name held by two elements at once aborts the transition, so a key is held by one element on a page. An element that survives the change is named with `PrestoSelf`, a container whose surviving children move as their siblings resize takes `PrestoItems`, which names each direct child the same way, and a part of a component that is rebuilt, such as a tab's light, is named with `transition(key)`. An element that moves from one view to another takes `travel(key)`, `expand(key)` or `unfold(key)`, and a control that a larger view opens out of takes `launcher(key)`, the view taking the same key. A `Presto` style is a view transition class, so many named elements share it.

A named element is a backdrop root, so a `backdrop-filter` within it blurs nothing behind it. The element carrying the filter is named, never an ancestor of it.

Every view transition starts through `Document.viewTransition` in `koala.dom`, never `startViewTransition` directly. A call made while a transition waits to capture the page joins it, so the changes of one state update animate together rather than the last cutting the others short. A call made while a transition animates runs its update at once, shown in the live new state, since a second transition would skip the first. `travel(key)` names a traveler, sized to its content and shown only in its new state as it moves and scales. `expand(key)` names an expander, its box growing or shrinking between the two states, both shown at their natural size with the new over the old as the old fades out, so a translucent fill eases into its own color. `unfold(key)` names an unfolder, which becomes an element of another kind: its box carries `ZenBg` as it grows, both states at their natural size, the old leaving before the new arrives, so translucent fills never show both. `launcher(key)` names a launcher, which keeps its size at the center of a box that shrinks onto it, while the view it ends leaves quickly. All four stay unnamed in a component's own changes (`Items`, `Order`, `Tabs`), carried inside what holds them. An update made by a view goes through `ViewScope.viewTransition`, which skips it once the view's content is cleared or disposed, since an earlier update of the same transition may have disposed it. A component that starts its own changes passes a `PrestoType`, and its stylesheet names its elements only under `activeTransition(type)`, so they stay out of other transitions: an `itemsBlock` or `orderColumn` pops its items only in its own changes, a `transTabs` slides its light and panels only in a switch of tabs, with the direction as a second type, and a root change made with transition, as `rootSwitch` with `isTransition` makes, runs as `PrestoType.Root`.

## Stylesheets

A stylesheet declared in Kotlin is written as `docs/css-style.md` specifies.

A stylesheet that serves a single component is declared in that component's file, with its classes in an object named for the component, as `CellGrid.Base` in `cellGrid.kt`.

A stylesheet is served only once it is listed in `KtStyles` in `web/src/commonMain/kotlin/streetlight/web/page/siteStyles.kt`.

`KoalaTheme` holds the theme's values. `Koala` is the default instance. The theme's custom properties are declared in `KoalaVar` and set by `RootCss`. `ThemeCss` keeps the theme's plain styles and its `@property` registrations. A base color, such as `--green`, is set from an `Rgb` in `KoalaTheme`, never as literal channels, so Kotlin code can read the same color. Its `-fg` and `-bg` variants are mixed from it.

## Shine Surface

`ShineBg` is paper tinted with ink, lit by the page's glows as if they shone on the element from around it, the cousin of compose's `shineBg()` and kept in step with it. Each glow pools on the edge its direction from the page's center points to. That point is computed in Kotlin, as CSS cannot, and set by the theme beside the glow's other properties.

## Inline Style Utilities

`ModifierUtility.kt` holds `StyleValue` vals, each one a `Style` from `Css` bound to a value. Each is named for the property followed by the value, in PascalCase.

`--unit` is the spacing unit, `KoalaTheme.spacingUnit`: the shortest distance that shows two elements are separate. Spacing is a whole multiple of it, building the hierarchy of grouping: an item's elements are one unit apart and the item has one unit of padding, so two items' content is two units apart. Its value sets the density of the page.

A `Style<LinearDimension>` invoked with an `Int` yields a multiple of `--unit`. Invoked with a `LinearDimension` it yields that dimension unchanged.

`Css` lists the standard descriptors first and the custom ones after.

A style that changes a single property value is a `StyleValue` rather than a utility class. A utility class remains where the style must not override a class already held by the element.

`Css` defines each property descriptor. `ModifierUtility.kt` exposes the most frequently used descriptors as package-level `get()` vals, so that `MinHeight(8)` resolves through the `invoke` operators in `StyleValue.kt`.

An invoker utility is a package-level `get()` val returning a `Css` descriptor, called with the value. A value utility is a `val` bound to a descriptor and a value, such as `AlignItemsCenter`. A value utility keeps its name when it replaces a utility class, so call sites are unchanged. An invoker utility replaces a name such as `MinHeight8` with the call `MinHeight(8)`.

An attribute set often has an invoker utility too, returning its `Attribute`, as in `AriaLabel("Record")`.

`IconSize` sets the height of every icon within an element, or of an icon itself, as `row(IconSize(5))`. An icon is 3 units tall unless told otherwise, and a button of text is 5. A component whose icons keep one size wherever it sits, such as a tab or a chip, sets it on them, and a popover starts over at the default. It does not choose the artwork, so a large icon still names its `large` file.

A utility class that becomes a `StyleValue` has its declaration and rule removed.

A descriptor for a value that is a plain number is typed `Number` or `Int`. Otherwise it takes the `kotlinx.css` type for the value. Where `kotlinx.css` has no type for the property, the descriptor takes the enum of a related property whose values are all valid for it, or `String` when none fits.

A utility that sets more than one property remains a utility class.

A descriptor called rarely has no package-level `get()` val and is invoked through `Css`, as in `Css.Top(1)`.

A value utility for a zero length is written with `0.px`, because the `Int` invoker yields `calc(var(--unit) * 0)`.

A value utility whose name equals a `kotlinx.css` type qualifies that type in its initializer, as in `kotlinx.css.FlexWrap.wrap`.

Modifiers are imported with `koala.modifier.*`, not by name.

A property with few variations in use is defined in `ModifierUtility.kt` as a fixed `StyleValue`, such as `Flex1` and `BorderRadius1`. A property whose values are kept consistent across the app is also a fixed `StyleValue`, such as `Gap2Px`.

## App Layers

`AppLayer` names the layers of the page and carries the `z-index` each one sets.

| Layer | Sets | Holds |
|---|---|---|
| `Backdrop` | `-1` | The glow behind the page, painted by `body::before` |
| `Body` | Nothing | Route content, at the default |
| `Overlay` | `2` | The fixed overlay above the content |
| `AboveOverlay` | `3` | Content that must cover the overlay |

An element takes a layer through `AppLayer.Foo.mod`. A stylesheet rule with no element to modify interpolates `AppLayer.Foo.zIndex`, so the value is written once.

`z-index` orders siblings within one stacking context, so a layer holds only where the element resolves against the root. An ancestor with a `filter`, such as `Blur`, forms its own context and traps every layer inside it.

Ordering within a layer is document order, and a `z-index` set for that, such as one child of a component over another, is a local value and not an `AppLayer`.

## Other Files

| File | Holds |
|---|---|
| `KoalaBody.kt` | Ids and attributes of the body element, and the screen selector generator |
| `ScriptBuilder.kt` | `jsScriptOf`, which assembles JS text from `JsFunction`s |
| `Rgb.kt` | `Rgb` and its hex conversions |
