# Readout Legibility

Over a loud recording, the time and "Click: On" in the mic's readout are drawn in the same color as the wave behind them, and are hard to read.

Seen in the mic lab, which copies the ship's styles. The ship has the same colors: both the text and a recorded wave are `InkDim`.

## Fix

The lab gives `Time` and `Status` a plate of the readout's own color, which costs no layout:

```css
$Time, $Status {
    padding-inline: 0.35em;
    border-radius: 0.25rem;
    background: color-mix(in srgb, ${KoalaVar.VoidBg} 80%, transparent);
}
```

## Also

A mic with no gear puts the readout at the right end of the pill, where its square corners poke past the curve. The lab rounds them with `:last-child`, at 4 units, and moves the text in to match.
