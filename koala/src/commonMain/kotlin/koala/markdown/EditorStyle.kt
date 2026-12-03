package koala.markdown

import koala.modifier.Class
import koala.modifier.enumAttributeOf
import koala.modifier.intAttributeOf
import koala.markdown.ContentBlock
import koala.modifier.DisplayStyle
import koala.modifier.KoalaVar
import koala.modifier.TypographyStyle

/** The classes and attributes of the markdown editor. */
object EditorStyle {
    val Container = Class("mde")
    val SWYG = Class("swyg")

    val BlockType = enumAttributeOf<ContentBlock>("block-type")

    val Extra = Container.withBemElement("extra")
    val Emphasis = Container.withBemElement("emphasis")
    val Strong = Container.withBemElement("strong")
    val InlineCode = Container.withBemElement("inline-code")
    val Strikethrough = Container.withBemElement("strikethrough")
    val Text = Container.withBemElement("text")
    val LinkText = Container.withBemElement("link-text")
    val Url = Container.withBemElement("url")
    val Space = Container.withBemElement("space")

    val HeadingLevel = intAttributeOf("heading-level", true)
    val HeadingFiligree = Container.withBemModifier("filigree")

    val TableRow = Container.withBemElement("table-row")
    val TableCell = Container.withBemElement("table-cell")
    val TableTail = Container.withBemElement("table-tail")

    val NoEdit = Container.withBemModifier("no-edit")
    val WithImage = Container.withBemModifier("with-image")
}

// language="CSS"
val TextEditorCss get() = with(EditorStyle) { """
$Container {
    display: flow-root;
    outline: none;
    padding: ${KoalaVar.Unit};
    font-size: ${TypographyStyle.ParagraphSize};
    background-color: ${KoalaVar.ZenBg};
    color: rgb(${KoalaVar.Ink});
    line-height: ${TypographyStyle.ParagraphLeading};
    white-space: pre-wrap;

    border: 2px solid ${KoalaVar.VoidBorderColor};
    border-radius: ${KoalaVar.CurveUnit};
    box-shadow: ${KoalaVar.InputShadow};
    
    > * {
        min-height: 1lh;
    }
    
    ${BlockType.selector(ContentBlock.Heading)} {
        font-weight: bold;
        font-size: 2rem;
        text-align: center;
        font-family: ${TypographyStyle.SansFamily};
        
        &${HeadingLevel.selector(1)} {
            font-size: ${TypographyStyle.Heading1Size};
            font-weight: ${TypographyStyle.Heading1Weight};
        }
        
        &${HeadingLevel.selector(2)} {
            font-size: ${TypographyStyle.Heading2Size};
            font-weight: ${TypographyStyle.Heading2Weight};
        }
        
        &${HeadingLevel.selector(3)} {
            font-size: ${TypographyStyle.Heading3Size};
            font-weight: ${TypographyStyle.Heading3Weight};
        }
        
        &${HeadingLevel.selector(4)} {
            font-size: ${TypographyStyle.Heading4Size};
            font-weight: ${TypographyStyle.Heading4Weight};
            text-transform: uppercase;
        }
        
        &${HeadingLevel.selector(5)} {
            font-size: ${TypographyStyle.Heading5Size};
            font-weight: ${TypographyStyle.Heading5Weight};
        }
        
        &${HeadingLevel.selector(6)} {
            font-size: ${TypographyStyle.ParagraphSize};
        }
        
        &$HeadingFiligree {
            overflow: clip;
            text-overflow: clip;
            &::before,
            &::after {
                content: "";
                display: inline-block;
                width: 50%;
                height: 2px;
                vertical-align: middle;
                background-color: currentColor;
                opacity: ${DisplayStyle.LowOpacity};
            }
            
            &::before { margin-inline: -50% 1rem; }
            &::after { margin-inline: 1rem -50%; }
        }
    }
    
    ${BlockType.selector(ContentBlock.Code)} {
        font-family: ${TypographyStyle.MonoFamily};
        background: ${KoalaVar.ZenBg};
        border-radius: calc(2px * ${KoalaVar.Curve});
    }
    
    ${BlockType.selector(ContentBlock.Image)},
    ${BlockType.selector(ContentBlock.Paragraph)} {
        &$WithImage {
            &::before {
                content: "";
                background-image: var(--inline-image);
                background-size: cover;
                border-radius: ${KoalaVar.CurveUnit};
                float: right;
                clear: right;
                width: 20%;
                aspect-ratio: 3 / 2;
                margin-left: 1rem;
                margin-bottom: 1rem;
            }
        }
    }
    
    ${BlockType.selector(ContentBlock.Table)} {
        font-family: ${TypographyStyle.MonoFamily};
    }
    
    /* Inline styling */
    
    $Emphasis {
        font-style: italic;
    }
    
    $Strong {
        font-weight: bold;
    }
    
    $InlineCode {
        font-family: ${TypographyStyle.MonoFamily};
        color: ${KoalaVar.GreenFg};
        border-radius: calc(2px * ${KoalaVar.Curve});
    }
    
    $Strikethrough {
        text-decoration: line-through;
    }
    
    :not(${BlockType.selector(ContentBlock.Code)}) {
        $InlineCode {
            background: ${KoalaVar.ZenBg};
        }
    }
    
    $Extra {
        color: ${KoalaVar.PrimaryFg};
    }
    
    &$SWYG {
        $Extra {
            display: none;
        }
    
        ${BlockType.selector(ContentBlock.Table)} {
           display: grid;
            
            $TableRow {
                display: grid;
                grid-column: 1 / -1;
                grid-template-columns: subgrid;
            }
            
            $TableTail {
                white-space: nowrap;
            }
        }
    }
    
    $NoEdit {
        user-select: none;
    }
}
""" }