# Seller Config

Rename `sellerSection` to `sellerConfig`. It opens with the status of the Stripe connection and a button that opens a dialog, and the dialog holds the `SellerStage` content. The space below the status will later hold the seller's services.

## Steps

1. 🍻 `sellerConfig`: a row of the status label and a "Manage" button, then a `dialog` holding `sellerStageContent`.
2. 🍻 Move the `SellerStage` content into the private `sellerStageContent`, unchanged.
3. 🍻 Rename `SellerSectionTest` to `SellerConfigTest`; each test reads the status, then opens the dialog. Add a test that the status shows while the dialog content stays hidden.
4. 🍻 Compile `web` and run the view suite: 21 passed.

## Decisions

- The dialog is a plain `dialog` with a `button`, not `buttonDialog`, which prefixes its label with an emoji.
- The status labels and their colors are private extensions on `SellerStage` beside `sellerConfig`: Restricted takes `CautionFg`, Ready takes `ValidFg`.
- The button reads "Manage" at every stage.

## Open Questions
