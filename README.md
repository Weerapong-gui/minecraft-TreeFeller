# TreeFeller

Paper plugin (Minecraft 26.3). Hold an axe and tap sneak quickly: a meter fills above the hotbar
(**Tree Feller ▰▰▰▱▱**). When full, felling switches **ON** (beacon sound) and stays on: every tree you cut comes
down whole. Fill the meter again to switch it **OFF**.

- Logs connected to the cut (diagonals too, never below it) of the same wood, up to `max-logs`.
- Only trees: the logs must touch natural leaves (or nether wart / shroomlight), so log builds are safe.
- Every log is broken as the player (`Player#breakBlock`), so drops, Fortune/Silk Touch and other
  plugins' break events work, and the axe loses durability per log with Unbreaking applied. If the axe
  breaks, felling stops (unless AutoRefill puts another axe in hand).
- Works for Bedrock players too (sneak and action bar).

```yaml
taps: 5            # sneak taps to fill
decay-ticks: 15    # one step drains after this long idle
max-logs: 128
require-leaves: true
```

Build: `./build.sh /path/to/paper-server-dir` -> `build/TreeFeller.jar`

## License

[MIT](LICENSE)
