@file:Suppress("CssInvalidPropertyValue", "CssInvalidFunction")

package koala.model

import koala.Asset
import koala.modifier.*
import koala.component.IconStyle
import kotlinx.css.LinearDimension
import kotlinx.css.px
import kotlinx.css.properties.Angle

object MarkerStyle {
    val Root = Class("map-marker")
    val Base = Class("marker-base")
    val Bearing = Class("marker-bearing")
    val Travel = Class("marker-travel")
    val Thumb = Class("marker-thumb")
    val Icon = Class("marker-icon")
    val Body = Class("marker-body")
    val Label = Class("marker-label")

    val BodySize = Var<LinearDimension>("body-size")
    val MarkerSvg = Var<Asset>("marker-svg")
    val MarkerBearing = Var<Angle>("marker-bearing")

    val MarkerBorder = Var<Rgb>("marker-border")

    val MapTextShadow = listOf(TextShadow(Rgba(KoalaVar.Paper, .2), 1.px, 2.px), TextShadow(Rgb(KoalaVar.Paper), 0.px, 12.px)).joinToString()

    val LabelMod = modify(Bold, MaxWidth(28), TextOverflowEllipses, TextShadow)
}

// language="CSS"
val MarkerSheet get() = with(MarkerStyle) { """
/* Focus Properties */
$Root$Focus {
    z-index: 1;
        
    $Base$Scale {
        transform: scale(1.5);            
    }
    
    $Thumb {
        border-radius: 4px;
    }
    
    $Label {
        opacity: 1;
    }
}

$Base {
    cursor: pointer;
    position: relative;
    width: 0;
    height: 0;

    transition: ${MagicStyle.Transition.Transform};
    text-shadow: $MapTextShadow;
    
    > * {
        position: absolute;
        top: 0;
        left: 0;    
    }
    
    &:hover {
        opacity: 1 !important;
    }
}

/* Turns the marker to its bearing, its icon drawn pointing up */
$Base$Bearing {
    rotate: $MarkerBearing;
    transition: ${MagicStyle.Transition.Transform}, rotate 1000ms ease-out;
}

$Body {
    transform: translate(calc($BodySize / -2), calc($BodySize / -2));
    opacity: 1;
    transition: ${MagicStyle.Transition.Opacity};
    font-size: 1rem;
    
   @starting-style {
        opacity: 0;
    }
}

$Travel {
    display: grid;
    place-items: center;
    width: $BodySize;
    height: $BodySize;
}

$Thumb {
    ${MarkerBorder.identifier}: 255, 255, 255; 

    width: $BodySize;
    height: $BodySize;
    max-width: none;

    border-radius: calc($BodySize / 2);
    overflow: clip;

    border: 2px solid rgba($MarkerBorder, 0.6);

    transition: ${MagicStyle.Transition.Opacity}, ${MagicStyle.Transition.BorderRadius};
}

$Icon {
    width: $BodySize;
    height: $BodySize;
    
    transition: ${MagicStyle.Transition.Opacity}, ${MagicStyle.Transition.BorderRadius};
}

$Label {
    transform: translate(-50%, calc(50% + .1rem)); /* below body */
    pointer-events: none;
    opacity: 0;
    font-weight: 700;

    max-width: 6rem;
    overflow: hidden;
    text-overflow: ellipsis;
    white-space: nowrap;

    transition: ${MagicStyle.Transition.Opacity};
}

""" }