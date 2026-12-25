@file:Suppress("MarkdownIncorrectTableFormatting")

package streetlight.web.shell

import kampfire.api.toMarkdown
import koala.modifier.*
import kotlinx.html.FlowContent
import streetlight.web.layout.mainBody
import streetlight.model.ui.FrontDeskRoute
import streetlight.model.ui.StarConfigRoute
import koala.component.*
import koala.markdown.*
import koala.page.*

fun FlowContent.privacyPolicyShell() {
    mainBody("privacyPolicyShell.kt") {
        column(PrivacyPolicyKey.id, Gap(8)) {
            section {
                filigree {
                    heading1("Privacy on Streetlight", Shrinkable)
                }
                card(modify(ZenBg, Padding(4))) {
                    markdown(PrivacyIntro)
                }
            }

            // td: table of contents

            section {
                filigree {
                    heading2("Information you share")
                }
                card(modify(ZenBg, Padding(4))) {
                    markdown(InformationYouShareContent)
                }
            }
        }
    }
}

object PrivacyPolicyKey {
    val id = Id("privacy-policy")
}

// language="MD"
val PrivacyIntro get() = """

We built Streetlight to have a high level of transparency and control over the information you share. Here is what we collect, why we collect it, and what you can control.

### In a nutshell---
* We aim to collect only the information the site's features need. It is possible to use many features without creating an account. !["I need my privacy"](/www/lottie/astronaut-reading.json) 
* We do not sell or give information to third parties beyond the functionality of site features and a lawful subpoena by a recognized authority. 
* We do not show ads or share information with advertisers.
* We provide functionality to help you keep track of what information you share and easily remove it.
* Streetlight is open source and can be inspected to verify an effective implementation of these policies. 

#### Important limitations 
Sharing information on the internet carries risk that is difficult to completely safeguard against. For example, it is possible for third parties to access websites and gather public information on individuals and the community.  

Streetlight is at an early stage of development, and you may run into bugs or missing features. We'd appreciate hearing about any problems or suggestions on the [Help & Feedback](${FrontDeskRoute.toRelativePath()}) page.

""".toMarkdown()

// language="MD"
val InformationYouShareContent get() = """

Streetlight is a public forum. Information you share can be seen by anyone, with a few exceptions:

* Direct messages to other users
* Private account information, such as your email address
* Private feedback and reports
* E-commerce transactions

#### Events and locations---

Events and locations are a shared record that the community builds together. When you add one or change it, we keep a history of the change with your username.

Please do not share a home address without direct permission.

#### Images---

When you upload a photo, we store resized copies. Meta-information associated with the photo, such as where it was taken, is not kept.

When you share a link for an event or a location, we look on that page for a preview image and show it with the event or location.

#### Direct messages---

Direct messages are private to the people in the conversation. They are stored on our server without end-to-end encryption, so please do not use them to send passwords or other secrets.

""".toMarkdown()

// language="MD"
val YourAccountContent get() = """

You can browse nearly all of Streetlight without an account. An account is needed to post or join a conversation.

#### Guest accounts---

The only information needed to create a guest account is a username. Authentication and access to the account are supported by a browser cookie, so you lose access if you clear your cookies.

#### Registered accounts---

A registered account has a password, so you can sign in from any device. We store a hash that can check your password, and not the password itself.

An email address is optional. We use it to verify that it is yours, to reset your password, and to tell you when your password or email address changes. If you claim a location or an event as its host, we may use it to contact you.

#### Deleting your account---

You can delete your account at any time from your [account page](${StarConfigRoute().toRelativePath()}). We automatically delete a guest account after 30 days without activity. Account deletion is permanent and irreversible.

##### What we delete

* **Private information**: your profile, email address, settings, sessions and likes.
* **Personal content**: your music, skills and offerings. If you use Streetlight for e-commerce, we also delete our record of your payments and customers. Your Stripe account is not affected.
* **Posts**: your posts, comments and media, including their images and audio. If another user replied to your comment, we delete your name and your words, and an empty comment marked "[deleted]" is kept above the reply.

##### What we keep

* **Events, locations and galaxies** you added are kept as part of Streetlight's public data. Your name is removed, and the associated images are kept.
* **Direct messages** you sent are kept in the recipient's inbox. Your name is removed.
* **Feedback, bug reports, and edits to events and locations** are kept. Your name is removed.
* **Payments** you made are kept in the seller's records, with the email address you paid with.
* **Returned email**: if email we sent to your address was returned, we keep the address so that we do not write to it again.
* Any **song title** or **artist name** you shared may be kept.
* **Backups** of our database are deleted after 30 days. Until then, they contain the information you deleted.

##### Preserving your posts after you leave

By default, we delete your posts with your account. If you wish, your posts can be preserved with your name removed. This setting can be configured on the [account page](${StarConfigRoute().toRelativePath()}). The author of a preserved post is shown as "Someone".

""".toMarkdown()

// language="MD"
val CollectedAutomaticallyContent get() = """

Some information is collected as you use the site. We use it to run Streetlight, and never for advertising or tracking.

#### Cookies and browser storage---

We use cookies to keep you signed in. Your preferences, your username for the sign-in form, and the last place you viewed on the map are stored in your browser and not on our server.

#### Your location---

The map can show your location if you give your browser permission. Currently, your location is used only in your browser and is not sent to our server. We are working on a feature that will allow you to share information based on your device location.

#### Server logs---

Our server keeps a log of the requests it receives, with the IP address and browser of each. We use the log to find problems and prevent abuse, and delete it after 14 days.

#### Feedback and bug reports---

Feedback and bug reports include your browser and the size of its window. A bug report also includes the page it was sent from.

""".toMarkdown()

// language="MD"
val ThirdPartiesContent get() = """

We do not sell your information. We share it only to provide the features of the site, or when the law requires it.

#### Services we use---

* **OVH** hosts our server, and the images and audio you upload.
* **Postmark** delivers our email.
* **Stripe** processes payments and the accounts of sellers.
* **OpenStreetMap** receives the places and addresses you search for.

#### Services your browser connects to---

Your browser loads fonts, scripts and maps from Google, jsDelivr, Cloudflare, OpenFreeMap and Amazon. Each of these services can see your IP address, and so can OpenStreetMap when you search for a place.

#### AI services---

We use AI services for some of the work of running Streetlight, such as investigating a problem. We share only the information needed for the task at hand. Our system prevents your email address, name, direct messages, payments and IP address from being shared as part of this process.

#### Legal requests---

We provide information in response to a lawful subpoena by a recognized authority.

""".toMarkdown()
