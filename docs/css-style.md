# CSS Style

Guidelines for writing CSS that hold across the project, beyond what each README specifies for its folder. The place of each stylesheet and the way it is served are specified in [`koala.modifier`](../koala/src/commonMain/kotlin/koala/modifier/README.md).

## Properties

A rule sets the properties that do the job, and no more. A property that changes nothing on the element is left out.

## Stylesheets in Kotlin

A `*Css.kt` file is a hybrid Kotlin and CSS file. It declares each class it styles as a `Class` val at the top, followed by the stylesheet text as a raw string in a `val FooCss get()`, annotated `// language="CSS"`. The `Css` suffix is reserved for these files; a file of CSS values without a stylesheet, such as the custom property of a color, takes another name.

```kotlin
val Foo = Class("foo")

// language="CSS"
val FooCss get() = """
$Foo {
    display: flex;
}
"""
```

The stylesheet refers to each class by interpolating the val, as in `$Foo`, and never by writing the selector, except for classes owned by another library. A class declared in an object is interpolated with the getter wrapped in `with(FooObject) { """ ... """ }`.

A comment inside the stylesheet string is a CSS comment, `/* ... */`, never a Kotlin `//` comment.

### Theme Variables

Every theme custom property is declared in `KoalaVar` and set in `setKoalaVars`, on `:root` or `body`. A stylesheet consumes theme variables and never sets them. It reads one by interpolating the val with its object, as `${KoalaVar.PrimaryButtonBg}`, never with `with(KoalaVar)`, whose names can shadow `Class` vals. A custom property local to one stylesheet stays in that stylesheet. A value that never cascades is a Kotlin val, not a custom property, declared on the `-Style` object of the stylesheet that mainly reads it, as `DisplayStyle.StrongBlur`. That stylesheet reads it through `with`; others read it through the object.

## Layout of Rules

A rule of one or two declarations that fits on one line is written on one line. A family of such rules is written as consecutive lines with no blank line between them, and the property names and values on those lines are aligned in columns.

```css
.small  { gap: 2px;  }
.medium { gap: 8px;  }
.large  { gap: 16px; }
```

## Modifiers and Stylesheets

A stylesheet holds the presentation unique to a component, usually layout that must come as a package. A property that a modifier can set on the element is set with the modifier, unless it changes with presentation declared in a stylesheet, such as a mode or a container query.

Brevity also decides. A single rule in the component's stylesheet takes the place of the same modifier repeated across several elements, such as one rule that selects each level of a heading in place of a modifier on each.

## Sizing Children

A container sizes its direct children through a child rule in its stylesheet, as `CellGrid.Base` does with `> * { flex: 1; min-width: var(--unit-16); }`. An element is not wrapped only to size it.

A flex item sized by its container has an explicit `min-width`.

A default that a modifier on the child may override is written with the container in `:where()`, as `:where($Container) > input`, so the rule has no more specificity than its element selector and a modifier's class wins.

## Inline Styles

A modifier is for a static style. A style that changes, such as one a mode switches, is declared in the stylesheet, since an inline style outranks every rule that would change it.

Converting a class to an inline style is preceded by an analysis of the DOM structure and the stylesheets, for any rule that sets the same property on an element that carries the modifier.
