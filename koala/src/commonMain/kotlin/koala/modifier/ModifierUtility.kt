package koala.modifier

import kotlinx.css.*
import kotlin.uuid.Uuid

val AriaLabel get() = Attribute.AriaLabel
/** The size of the icons within an element, or of an icon itself. */
val IconSize get() = KoalaVar.IconSize

val Height get() = Css.Height
val MinHeight get() = Css.MinHeight
val MaxHeight get() = Css.MaxHeight
val Width get() = Css.Width
val MinWidth get() = Css.MinWidth
val MaxWidth get() = Css.MaxWidth

val Padding get() = Css.Padding
val PaddingTop get() = Css.PaddingTop
val PaddingRight get() = Css.PaddingRight
val PaddingBottom get() = Css.PaddingBottom
val PaddingLeft get() = Css.PaddingLeft
val PaddingX get() = Css.PaddingInline
val PaddingY get() = Css.PaddingBlock
val Margin get() = Css.Margin
val MarginRight get() = Css.MarginRight
val MarginBottom get() = Css.MarginBottom
val MarginLeft get() = Css.MarginLeft
val MarginTop get() = Css.MarginTop
val Gap get() = Css.Gap
val FlexBasis get() = Css.FlexBasis
val FlexShrink get() = Css.FlexShrink
val ColorBg get() = Css.BackgroundColor
val ColorFg get() = Css.Color

val JustifyContentCenter = Css.JustifyContent.of(JustifyContent.center)
val JustifyContentStart = Css.JustifyContent.of(JustifyContent.flexStart)
val JustifyContentEnd = Css.JustifyContent.of(JustifyContent.flexEnd)
val JustifyContentSpaceBetween = Css.JustifyContent.of(JustifyContent.spaceBetween)
val JustifyContentSpaceAround = Css.JustifyContent.of(JustifyContent.spaceAround)
val JustifyContentStretch = Css.JustifyContent.of(JustifyContent.stretch)

val TextAlignLeft = Css.TextAlign.of(TextAlign.left)
val TextAlignCenter = Css.TextAlign.of(TextAlign.center)
val TextAlignRight = Css.TextAlign.of(TextAlign.right)

val FlexDirectionRow = Css.FlexDirection.of(FlexDirection.row)
val FlexDirectionColumn = Css.FlexDirection.of(FlexDirection.column)
val FlexDirectionRowReverse = Css.FlexDirection.of(FlexDirection.rowReverse)
val FlexDirectionColumnReverse = Css.FlexDirection.of(FlexDirection.columnReverse)

val FlexWrap = Css.FlexWrap.of(kotlinx.css.FlexWrap.wrap)
val FlexWrapReverse = Css.FlexWrap.of(kotlinx.css.FlexWrap.wrapReverse)

val ObjectFitCover = Css.ObjectFit.of(ObjectFit.cover)
val ObjectFitContain = Css.ObjectFit.of(ObjectFit.contain)
val ObjectFitFill = Css.ObjectFit.of(ObjectFit.fill)
val ObjectFitScaleDown = Css.ObjectFit.of(ObjectFit.scaleDown)

val ObjectPositionCenter = Css.ObjectPosition.of("center")

val Aspect1 = Css.AspectRatio.of(1)
val Aspect2By1 = Css.AspectRatio.of(2)
val Aspect3By2 = Css.AspectRatio.of(1.5)
val Aspect3By1 = Css.AspectRatio.of(3)
val Aspect4By3 = Css.AspectRatio.of(4.0 / 3.0)

val ZIndex1 = Css.ZIndex.of(1)
val ZIndex2 = Css.ZIndex.of(2)
val ZIndex3 = Css.ZIndex.of(3)

/** Names the element [name] for view transitions, pairing it with the element of the same name on the other side. */
fun transition(name: String) = Css.ViewTransitionName.of(name)
fun transition(uuid: Uuid) = transition("id-${uuid}")

/**
 * Names the element [key] as a traveler: in a view transition, it moves and scales from where the element named [key]
 * was to where it is, shown only in its new state.
 */
fun travel(key: String) = modify(PrestoTravel, PrestoName.of(key))

/**
 * Names the element [key] as an expander: in a view transition, its box grows or shrinks from the element named [key]
 * before, both states shown at their natural size, the new over the old.
 */
fun expand(key: String) = modify(PrestoExpand, PrestoName.of(key))

/**
 * Names the element [key] as an unfolder: in a view transition, it becomes the element named [key] on the other side,
 * of another kind, its box carrying a fill as it grows or shrinks, the old state leaving before the new arrives.
 */
fun unfold(key: String) = modify(PrestoUnfold, PrestoName.of(key))

/**
 * Names the element [key] as a launcher: the control that the element named [key] opens out of and folds back into,
 * kept at its natural size as the box shrinks onto it.
 */
fun launcher(key: String) = modify(PrestoLauncher, PrestoName.of(key))

val ContainerTypeInlineSize =Css.ContainerType.of(ContainerType.inlineSize)

val Top0 = Css.Top.of(0.px)
val Left0 = Css.Left.of(0.px)
val Bottom0 = Css.Bottom.of(0.px)
val Right0 = Css.Right.of(0.px)

val PositionSticky = Css.Position.of(Position.sticky)
val PositionRelative = Css.Position.of(Position.relative)
val PositionAbsolute = Css.Position.of(Position.absolute)

val AlignItemsCenter = Css.AlignItems.of(Align.center)
val AlignItemsStretch = Css.AlignItems.of(Align.stretch)
val AlignItemsStart = Css.AlignItems.of(Align.flexStart)
val AlignItemsEnd = Css.AlignItems.of(Align.flexEnd)
val AlignContentStart = Css.AlignItems.of(Align.flexStart)

val AlignSelfStart = Css.AlignSelf.of(Align.start)
val AlignSelfCenter = Css.AlignSelf.of(Align.center)
val AlignSelfEnd = Css.AlignSelf.of(Align.end)
val AlignSelfStretch = Css.AlignSelf.of(Align.stretch)

val JustifySelfStart = Css.JustifySelf.of(JustifySelf.start)
val JustifySelfCenter = Css.JustifySelf.of(JustifySelf.center)
val JustifySelfEnd = Css.JustifySelf.of(JustifySelf.end)
val JustifySelfStretch = Css.JustifySelf.of(JustifySelf.stretch)

val PlaceSelfStart = Css.PlaceSelf.of(Align.start)
val PlaceSelfCenter = Css.PlaceSelf.of(Align.center)
val PlaceSelfStretch = Css.PlaceSelf.of(Align.stretch)
val PlaceItemsCenter = Css.PlaceItems.of(Align.center)
val PlaceContentEnd = Css.PlaceContent.of(JustifyContent.end)

val Margin1 = Margin(1)
val MarginAuto = Margin(LinearDimension.auto)
val MarginInlineAuto = Css.MarginInline.of(LinearDimension.auto)

val Height2Px = Height.of(2.px)

val Flex0 = Css.Flex.of(Flex(0))
val Flex1 = Css.Flex.of(Flex(1))
val Flex2 = Css.Flex.of(Flex(2))
val Flex3 = Css.Flex.of(Flex(3))
val Flex4 = Css.Flex.of(Flex(4))

val Gap0 = Css.Gap(0)
val Gap2Px = Css.Gap.of(2.px)

val MinHeight0 = MinHeight(0)
val Height100Pct = Height(100.pct)
val Width100Pct = Width(100.pct)
val WidthFitContent = Width.of(LinearDimension("fit-content"))

val DisplayNone = Css.Display.of(Display.none)
val DisplayFlex = Css.Display.of(Display.flex)
val DisplayBlock = Css.Display.of(Display.block)
val DisplayInline = Css.Display.of(Display.inline)
val VisibilityHidden = Css.Visibility.of(Visibility.hidden)

val Opacity0 = Css.Opacity.of(0)
val Opacity1 = Css.Opacity.of(1)

/** A solid border [width] wide in [color] on all four sides. */
fun Border(width: LinearDimension, color: Color) = Css.Border.of(Border(width, BorderStyle.solid, color))

/** A solid border [width] wide in [color] on all four sides. */
fun Border(width: LinearDimension, color: Var<Color>) = Border(width, color.color)

/** A solid outline [width] wide in [color], drawn outside the border. */
fun Outline(width: LinearDimension, color: Color) = Css.Outline.of(Border(width, BorderStyle.solid, color))

/** A solid outline [width] wide in [color], drawn outside the border. */
fun Outline(width: LinearDimension, color: Var<Color>) = Outline(width, color.color)

val BorderRadius0 = Css.BorderRadius(0)
val BorderRadius1 = Css.BorderRadius.curve(1)
val BorderRadius2 = Css.BorderRadius.curve(2)
val BorderRadius25 = Css.BorderRadius.curve(2.5)
val BorderRadius3 = Css.BorderRadius.curve(3)
val BorderRadius4 = Css.BorderRadius.curve(4)
val BorderRadius50P = Css.BorderRadius(50.pct)
val BorderRadiusPill = Css.BorderRadius(9999.px)
val BorderRadiusPillLeft = Css.BorderRadius(LinearDimension("${Curves(3.5)} 0 0 ${Curves(3.5)}"))

val MaxWidthTextBody = MaxWidth(108)

fun ColorBg(color: Color, percent: Int) = ColorBg(ColorMix(color, percent, Color.transparent))
fun ColorBg(pigment: Pigment) = ColorBg(pigment.color)
fun ColorBg(pigment: Pigment, percent: Int) = ColorBg(pigment.color, percent)