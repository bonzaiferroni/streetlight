@file:Suppress("CssOverwrittenProperties", "CssInvalidPseudoSelector")

package koala.modifier

const val CONTENT_PANEL_WIDTH_PX = 1080
const val RIGHT_PANEL_WIDTH_PX = 360
const val SIDE_PANEL_WIDTH_PX = 192
// language="CSS"
val StylesCss get() = """
html {
    font-size: 100%;
}

@media (max-width: 600px) {
    html {
        font-size: 87.5%; 
    }
}

body {
    font-family: ${TypographyStyle.SansFamily};
    font-size: ${TypographyStyle.ParagraphSize};
    line-height: ${TypographyStyle.ParagraphLeading};
    color: ${KoalaVar.InkFg};
    -webkit-font-smoothing: antialiased;
}

/* the page outside named elements changes in place during a view transition */
::view-transition-old(root) { display: none; }
::view-transition-new(root) { animation: none; }

/* view transitions keep Magic's time and easing */
::view-transition-group(*),
::view-transition-old(*),
::view-transition-new(*) {
    animation-duration: ${MagicStyle.MagicInterval};
    animation-timing-function: ${MagicStyle.MagicEasing};
}
@keyframes ${MagicStyle.Keyframes.HueSpin} {
    to { filter: hue-rotate(360deg); }
}

input[type="text"],
input[type="password"],
input[type="datetime-local"],
input[type="time"],
input[type="date"],
textarea {
    font-family: ${TypographyStyle.SansFamily};
    outline: none;
    padding: ${KoalaVar.Unit};
    font-size: ${TypographyStyle.ParagraphSize};
    background-color: ${KoalaVar.VoidBg};
    color: rgb(${KoalaVar.Ink});
    line-height: ${TypographyStyle.ParagraphLeading};

    border: 1px solid ${KoalaVar.VoidBorderColor};
    border-radius: ${KoalaVar.CurveUnit};
    box-shadow: ${KoalaVar.InputShadow};
}

input[type="checkbox"] {
    appearance: none;
    -webkit-appearance: none;

    background-color: ${KoalaVar.VoidBg};
    width: 1.5rem;
    height: 1.5rem;
    display: inline-grid;
    place-items: center;

    border: 1px solid ${KoalaVar.VoidBorderColor};
    border-radius: calc(0.25rem * ${KoalaVar.Curve});
    box-shadow: ${KoalaVar.InputShadow};
}

input[type="checkbox"]::before {
    content: "👍";
    font-size: 1rem;
    opacity: 0;
    transform: rotate(-90deg) scale(0.8);
    transition:
            opacity 150ms ease,
            transform 150ms ease;
}

input[type="checkbox"]:checked::before {
    opacity: 1;
    transform: rotate(0deg) scale(1);
}

select {
    border: none;
    padding: ${KoalaVar.Unit};
    font-size: 1rem;
    background-color: ${KoalaVar.VoidBg};
    color: rgb(${KoalaVar.Ink});

    outline: 1px solid ${KoalaVar.VoidBorderColor};
    border-radius: ${KoalaVar.CurveUnit};
    box-shadow: ${ButtonStyle.BtnTextShadow};
}

a {
    transition: color 0.3s ease;
}

p a {
    color: ${KoalaVar.PrimaryFg};
}

a:hover {
    /*color: rgb(${KoalaVar.Accent});*/
    animation: ${MagicStyle.Animation.GlowShadow};
}

label {
    display: inline-flex;
    align-items: start;
    gap: ${KoalaVar.Unit};
}

img {
    height: auto;
    display: block;
}

button {
    font-family: inherit;
}


"""