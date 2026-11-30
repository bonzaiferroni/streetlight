package koala.dom.component

import koala.component.BleedStyle
import koala.dom.AppendScope

/** A background that bleeds past the positioned box it sits in, behind the content around it. */
fun AppendScope.bleed() = div(BleedStyle.Bleed)
