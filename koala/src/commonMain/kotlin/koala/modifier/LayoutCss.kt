package koala.modifier

val Box = Class("box")
val Card = Class("card")
val FlexRow = Class("row")
val FlexColumn = Class("column")
val FlexReverse = Class("flex-reverse")
val Size100P = Class("size-100")
val FlexItems1 = Class("flex-items-1")
val Shrinkable = Class("shrinkable")
val MediaMdRow = Class("media-md-row")
val ContainerMdRow = Class("container-md-row")
val ContainerLgRow = Class("container-lg-row")
val ContainerLgColumn = Class("container-lg-column")
val ContainerMdMarginTop0 = Class("container-md-margin-top-0")

// language="CSS"
val LayoutCss get() = """
:root {
    --unit-1: ${KoalaVar.Unit};
    --unit-2: calc(${KoalaVar.Unit} * 2);
}

$FlexColumn, $FlexRow {
    display: flex;
    min-width: 0;
    gap: ${KoalaVar.Unit};
}

$FlexColumn {
    flex-direction: column;
    
    &$FlexReverse {
        flex-direction: column-reverse;
    }
}

$FlexRow {
    flex-direction: row;
     
    &$FlexReverse {
        flex-direction: row-reverse;
    }
}

$Card {
    display: flex;
    flex-direction: column;

    gap: ${KoalaVar.Unit};
    border-radius: calc(${KoalaVar.CurveUnit} * 2);
    background-color: ${KoalaVar.CardBg};
    padding: ${KoalaVar.Unit};
}

$Box {
    display: grid;
    
    > * {
        grid-area: 1 / 1 / 2 / 2;
    }
}

$Size100P { width: 100%; height: 100%; }

$FlexItems1 > * { flex: 1; }


@media (min-width: 600px) {
    $MediaMdRow { flex-direction: row; }
}

@container (min-width: 600px) {
    $ContainerMdRow        { flex-direction: row; }
    $ContainerMdMarginTop0 { margin-top:     0 !important; }
}

@container (min-width: 760px) {
    $ContainerLgRow    { flex-direction: row; }
    $ContainerLgColumn { flex-direction: column; }
}
"""
