package streetlight.web.model

import koala.SiteImage
import koala.model.Doc
import koala.model.docTreeOf
import koala.model.toTable

/** The site's own docs, such as About and Privacy. Their text is on the server, in `SiteDocSource`. */
object SiteDoc {
    /** The title of the privacy policy's section on accounts and their deletion, which its id is made from. */
    const val AccountTitle = "Your account"

    val About = Doc("about-streetlight", "About Streetlight")

    val Team = Doc("about-team", "The Team")

    val Ideas = Doc("about-ideas", "Theory")

    val Roadmap = Doc("about-roadmap", "Roadmap Page")

    val Privacy = Doc("privacy-policy", "Privacy on Streetlight", SiteImage.crossing)

    val Guidelines = Doc("interface-guidelines", "Interface Guidelines")

    val PageIntro = Doc("page-intro", "Page Intro")

    val Listing = Doc("listings", "Listings")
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
        add(SiteDoc.Guidelines) {
            add(SiteDoc.PageIntro)
            add(SiteDoc.Listing)
        }
    }
}

/** The site docs by id. */
val SiteDocTable by lazy {
    SiteDocTree.toTable()
}