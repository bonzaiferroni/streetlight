# Image Touch-up

Settle how images are uploaded and stored before `OfferingTable` takes one.

## Touch-up List

1. 🍻 **Sizes by target.** An upload names its `ImageTarget`, and the server stores the sizes that target uses. `imageConfigOf` takes a target in place of a list of sizes.
2. 🍻 **`TableImageConfig`.** A `DbService` held by each table only to read the current image; the table's DAO could read it.
3. 🍻 **Placement.** `checkImageAndStore` and `encodeImageAndStore` are `DataScope` functions in `routes`; they belong in `db.datascope/image.kt`.
4. 🍻 **Caller of a downloaded image.** Intentional: an image from an external source is not bound to a star.
5. 🍻 **Upload route.** `validateImage` and `detectFormatFromImage`, a prototype, buried with the leftover `println`s.
6. 🍻 **Download client.** `downloadImage` held its own `HttpClient`; it is now `ImageClient`, reached as `client.image`.

Later: no ownership check on an `imageId` before it is attached; replaced and unattached images are never cleaned up.

## 🍻 Step 1: Sizes by Target

- `ImageTarget` in `streetlight.model.data`, one value per kind of record that holds an image, and `Block` for layout blocks.
- `ImageTarget.sizes` in the server, beside `imageConfigOf`.
- `imageConfigOf(table, column, target)`; each table passes its target.
- The upload sends the target as a `target` form part beside `metadata`; the route encodes at its sizes.
- `ImageEditor` takes its target; each editor passes its own. `LayoutEditor` uploads as `Block`.

| Target | Sizes |
|---|---|
| `Event`, `Star`, `Offering` | Medium, Small, Thumb |
| `Location`, `Galaxy`, `City`, `Media`, `Block` | Large, Medium, Small, Thumb |

The sizes are those each table declares now; `Block` keeps the full set uploads used.

## 🍻 Step 2: ImageColumnTable

- `ImageColumnTable` replaces `TableImageConfig` and `imageConfigOf`: a table overrides `image` and `imageTarget`. `ImageTarget.sizes` moved into its file, and `TableImageConfigLegacy.kt` is gone.
- `ImageTableDao.readTableImage(table, id)` reads the current image; `checkImageAndStore` takes the table and reads it through `dao.image`.
- The logger in `checkImageAndStore.kt` names itself with a string, since a generic function cannot be taken as a callable reference.
- Server suite: 117 passed.

## 🍻 Steps 3 and 6

Carried out in `server-service.md`.
