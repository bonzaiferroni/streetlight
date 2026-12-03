package streetlight.web.view

import koala.modifier.*

object RouteDockStyle {
    val Container = Class("route-dock")
    val Glass = Container.withBemElement("glass")
    val RouteNow = Container.withBemElement("route-now")
    val Hidden = Container.withBemModifier("hidden")
    val Focus = Glass.withBemModifier("focus")
}

//language="CSS"
val RouteDockCss get() = with(RouteDockStyle) { """
$Container { transition: ${MagicStyle.Transition.Opacity}, ${MagicStyle.Transition.Transform}; }

$Container$Hidden {
    opacity: 0;
    transform: ${MagicStyle.SlideUpInitial};
}

$Container$Hidden $Glass { pointer-events: none; }

$Glass {
    color: rgba(${KoalaVar.Ink}, .8);
    background-color: rgba(${KoalaVar.Paper}, .6);
    pointer-events: auto;
}

/* a focus dock and its tray on the primary background, at the glass's .6 */
$Glass$Focus { background-color: color-mix(in srgb, ${KoalaVar.PrimaryFg} 25%, rgba(${KoalaVar.Paper}, .6)); }

$RouteNow { color: rgb(${KoalaVar.Ink}); outline: 2px solid rgb(${KoalaVar.Primary}); }
""" }
