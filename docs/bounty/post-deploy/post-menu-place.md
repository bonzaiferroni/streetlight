# Post Menu Place

Find a better place for a post's menu button on a feed row. For after the deployment.

## At Hand

- The "⋯" button of `postMenu` sits on the bottom-right corner of the flair, in the badge area (`FeedRowStyle.PostMenu`, [`FeedRow.kt`](../../../web/src/commonMain/kotlin/streetlight/web/layout/FeedRow.kt)), at `OpacityHalf`. It went there on 2026-12-22 so the row keeps its shape.
- It had been dropped in "refactored CellGrid" (`354a18d1e`, 2026-12-10), when it was a button beside the star toggle.
- The menu holds "report" for another streetlighter's post and "remove" for one's own.

## Check

The three feed modes (Minimal, Row, Grid), a curator's badge in place of the flair, and touch screens, where the button wants room to be pressed.
