package streetlight.web.model

import kampfire.api.toMarkdown
import koala.SiteImage
import koala.model.Doc
import koala.model.DocSection
import koala.model.docTreeOf
import koala.model.toTable
import streetlight.web.shell.AboutLuke
import streetlight.web.shell.CollectedAutomaticallyContent
import streetlight.web.shell.IdeasContent
import streetlight.web.shell.InformationYouShareContent
import streetlight.web.shell.PrivacyIntro
import streetlight.web.shell.ThirdPartiesContent
import streetlight.web.shell.YourAccountContent

/** The site's own docs, such as About and Privacy. */
object SiteDoc {
    /** The title of the privacy policy's section on accounts and their deletion, which its id is made from. */
    const val AccountTitle = "Your account"

    val About = Doc("about-streetlight", "About Streetlight", "[Intro Content]".toMarkdown())

    val Team = Doc("about-team", "The Team", listOf(
        DocSection("Luke", AboutLuke)
    ))

    val Ideas = Doc("about-ideas", "Theory", IdeasContent)

    val Roadmap = Doc("about-roadmap", "Roadmap Page", "[information]".toMarkdown())

    val Privacy = Doc(
        docId = "privacy-policy", title = "Privacy on Streetlight",
        sections = listOf(
            DocSection(null, PrivacyIntro),
            DocSection("Information you share", InformationYouShareContent),
            DocSection(AccountTitle, YourAccountContent),
            DocSection("Information collected automatically", CollectedAutomaticallyContent),
            DocSection("Information shared with third parties", ThirdPartiesContent),
        ),
        image = SiteImage.crossing
    )
}

/** The site docs as a tree, for their navigation. */
val SiteDocTree by lazy {
    docTreeOf {
        add(SiteDoc.About) {
            add(SiteDoc.Team)
            add(SiteDoc.Ideas)
            add(SiteDoc.Roadmap)
        }
        add(SiteDoc.Privacy)
    }
}

/** The site docs by id. */
val SiteDocTable by lazy {
    SiteDocTree.toTable()
}