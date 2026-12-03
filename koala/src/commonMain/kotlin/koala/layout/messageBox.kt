package koala.layout

import koala.modifier.Class
import koala.modifier.KoalaVar

object MessageBox {
    val Mod = Class("message-box")
    val Error = Class("message-box--error")
    val Success = Class("message-box--success")
}

// language="CSS"
val MessageBoxCss get() = with(MessageBox) { """
$Mod {
    position: relative;
    background: ${KoalaVar.PrimaryGradientBg};
    border-radius: ${KoalaVar.CurveUnit};
    overflow: hidden;
    white-space: pre-wrap;

    &$Error {
        background: ${KoalaVar.ErrorBg};
    }

    &$Success {
        background: ${KoalaVar.SuccessBg};
    }
}

$Mod::after {
    content: "";
    position: absolute;
    inset: 0;
    background: white;
    opacity: 0;
    animation: messageGlow 1s ease-in-out 3;
    pointer-events: none;
}

@keyframes messageGlow {
    0%, 100% { opacity: 0; }
    50% { opacity: .05; }
}
""" }