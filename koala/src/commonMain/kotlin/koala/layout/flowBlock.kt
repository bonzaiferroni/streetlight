package koala.layout

import koala.modifier.*

object FlowBlockStyle {
    val Class = Class("flow-block")
    val Crossing = Class.withBemModifier("crossing")
}

// language="CSS"
val FlowBlockCss get() = with(FlowBlockStyle) { """
    
$Class {
    min-width: 0;
    min-height: 0;
    
    &$Transitioning {
        opacity: 0;
        transition: ${MagicStyle.Transition.Opacity};
        pointer-events: none;
    
        &$Reveal {
            opacity: 1;
            pointer-events: auto;
        }
        
        &$SlideDown, &$SlideUp, &$SlideRight, &$SlideLeft {
            transition: ${MagicStyle.Transition.Opacity}, ${MagicStyle.Transition.Transform};
            
            &$Blur {
                transition: ${MagicStyle.Transition.Opacity}, ${MagicStyle.Transition.Transform}, ${MagicStyle.Transition.Filter};
            }
            
            &$Reveal {
                transform: translate(0px, 0px);
            }
        }
        
        &$SlideUp    { transform: ${MagicStyle.SlideUpInitial}; }
        &$SlideDown  { transform: ${MagicStyle.SlideDownInitial}; }
        &$SlideLeft  { transform: ${MagicStyle.SlideLeftInitial}; }
        &$SlideRight { transform: ${MagicStyle.SlideRightInitial}; }
        
        &$Scale {
            transition: ${MagicStyle.Transition.Opacity}, ${MagicStyle.Transition.TransformBounce};
            transform: scale(${MagicStyle.InitialScale});
            
            &$Reveal {
                transform: scale(1);            
            }
        }
        
        &$Blur {
            transition: ${MagicStyle.Transition.Opacity}, ${MagicStyle.Transition.Filter};
            filter: ${MagicStyle.MagicBlur};
        
            &$Reveal {
                filter: blur(0px);
            }
        }
    }
}

/* in a view transition, the new view fades in within the page's live snapshot, below the named elements over it */
$Class$Crossing > * {
    animation: flow-block-fade-in ${MagicStyle.MagicInterval} ${MagicStyle.MagicEasing};
}

@keyframes flow-block-fade-in {
    from { opacity: 0; }
}
"""}