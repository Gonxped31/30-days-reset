# ADR-0016: The NFC sticker ships with every trial; launch is Canada only

- Status: Accepted
- Date: 2026-12-16

## Context
Unlock needs a physical key (ADR-0003). In practice people will not print a QR code or buy an NFC tag themselves, so the key has to arrive with the product. Mailing something to people means a launch market, a fulfilment process and collecting a shipping address, which touches the privacy promise that nothing leaves the device.

## Decision
- The NFC sticker is core to onboarding and ships with every trial.
- Launch is Canada only. The Play listing is restricted to Canada.
- Fulfilment is self-ship by Canada Post Lettermail (about CAD 1.44; estimated about USD 1.84 per order all-in), in twice-weekly batches.
- Hardware: NTAG213 25 mm sticker on a printed card, pre-encoded. Buy 500 to 1,000 at a time and check each batch with TagInfo.
- The shipping address is the one stated exception to "nothing leaves the device". Everything else in `docs/privacy.md` is unchanged.

## Consequences
- Fulfilment cost sets a floor on pricing and on the trial-to-paid conversion needed to break even. Trial length, price, address form, supplier, abuse limits and retention wording are open questions (product-spec Q16 to Q21), not part of this decision.
- `docs/privacy.md`, the Data safety answers and the hosted privacy policy must describe the address before any address is collected.
- Restricting the listing to Canada is easy to widen later, but the country list, delivery promise and legal wording (Quebec Law 25, PIPEDA) are then different for each new country.
- Existing QR fallback and ADR-0003 are unchanged. Revisit if mail cost, delivery times or abuse make the model unviable.
