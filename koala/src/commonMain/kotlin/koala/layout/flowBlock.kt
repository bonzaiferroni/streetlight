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
        transition: var(--transition-opacity);
        pointer-events: none;
    
        &$Reveal {
            opacity: 1;
            pointer-events: auto;
        }
        
        &$SlideDown, &$SlideUp, &$SlideRight, &$SlideLeft {
            transition: var(--transition-opacity), var(--transition-transform);
            
            &$Blur {
                transition: var(--transition-opacity), var(--transition-transform), var(--transition-filter);
            }
            
            &$Reveal {
                transform: translate(0px, 0px);
            }
        }
        
        &$SlideUp    { transform: var(--slide-up-initial); }
        &$SlideDown  { transform: var(--slide-down-initial); }
        &$SlideLeft  { transform: var(--slide-left-initial); }
        &$SlideRight { transform: var(--slide-right-initial); }
        
        &$Scale {
            transition: var(--transition-opacity), var(--transition-transform-bounce);
            transform: scale(${MagicStyle.InitialScale});
            
            &$Reveal {
                transform: scale(1);            
            }
        }
        
        &$Blur {
            transition: var(--transition-opacity), var(--transition-filter);
            filter: var(--magic-blur);
        
            &$Reveal {
                filter: blur(0px);
            }
        }
    }
}

/* in a view transition, the new view fades in within the page's live snapshot, below the named elements over it */
$Class$Crossing > * {
    animation: flow-block-fade-in var(--magic-interval) var(--magic-easing);
}

@keyframes flow-block-fade-in {
    from { opacity: 0; }
}
"""}