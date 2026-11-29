# Create: Factory Controller

[CurseForge](https://www.curseforge.com/minecraft/mc-mods/create-factory-controller) |
[Modrinth](https://modrinth.com/mod/create-factory-controller) |
[Discord](https://discord.gg/yv77dsgeVx) |
[Manual](https://nbcss.github.io/create-factory-controller/manual/en/)

Having a large wall of factory gauges can get unwieldy. This addon introduces the "factory controller", where you can place factory gauges (and more) in a virtual dashboard, condensing the wall of gauges into a single block.

Additionally, using a factory controller allows you to:

- Quickly tune a new factory gauge to a network already tuned to by existing gauges. [🕮](https://nbcss.github.io/create-factory-controller/manual/en/dashboard.html#network-selector)
- Select and move multiple gauges at once. [🕮](https://nbcss.github.io/create-factory-controller/manual/en/dashboard.html#components)
- Save your setups in blueprints. [🕮](https://nbcss.github.io/create-factory-controller/manual/en/blueprint.html)
- See the item count labels of all gauges at once.
- Disable all factory gauges in the controller with redstone. [🕮](https://nbcss.github.io/create-factory-controller/manual/en/factory-gauge.html#redstone)
- Change individual connection's arrow bending path. [🕮](https://nbcss.github.io/create-factory-controller/manual/en/dashboard.html#connections)
- Display information with a display link. [🕮](https://nbcss.github.io/create-factory-controller/manual/en/factory-controller.html#display-link)
- Import existing gauge walls into a factory controller. [🕮](https://nbcss.github.io/create-factory-controller/manual/en/blueprint.html#import-world)

Factory gauges placed in factory controllers also receive a number of functional enhancements:

- More than 1 stack of the same ingredient.
- Up to 64 stacks of expected outputs.
- Mechanical crafting:
  - Crafting grid sizes up to 10×10. [🕮](https://nbcss.github.io/create-factory-controller/manual/en/factory-gauge.html#crafting)
  - Request ingredients in batches of up to 64. [🕮](https://nbcss.github.io/create-factory-controller/manual/en/factory-gauge.html#batch-crafting)
- Optionally ignore item NBT data. [🕮](https://nbcss.github.io/create-factory-controller/manual/en/factory-gauge.html#ignore-data)
- Custom-arrange ingredients into arbitrary patterns (for sequence assembly or vanilla crafter). [🕮](https://nbcss.github.io/create-factory-controller/manual/en/factory-gauge.html#ingredient-arrange)
- Produce only when there is demand, minimize intermediate items in storage. [🕮](https://nbcss.github.io/create-factory-controller/manual/en/factory-gauge.html#on-demand)
- Produce according to manually placed orders from a stock keeper. [🕮](https://nbcss.github.io/create-factory-controller/manual/en/factory-gauge.html#production-orders)
- Requests multiple sets of ingredients at once if stock allows. [🕮](https://nbcss.github.io/create-factory-controller/manual/en/factory-gauge.html#request-multiplier)
- Customize request interval of individual gauges. [🕮](https://nbcss.github.io/create-factory-controller/manual/en/factory-gauge.html#request-interval)
- Limit promises created by the gauge. [🕮](https://nbcss.github.io/create-factory-controller/manual/en/factory-gauge.html#promise)
- Limit promises by shared destination address. [🕮](https://nbcss.github.io/create-factory-controller/manual/en/factory-gauge.html#promise)

You can also place these in factory controllers:

- Redstone Link [🕮](https://nbcss.github.io/create-factory-controller/manual/en/redstone-link.html)
- Electron Tube: Perform boolean logic operations on redstone signals. [🕮](https://nbcss.github.io/create-factory-controller/manual/en/electron-tube.html)
- Arithmetic Tube: Perform arithmetic calculations on numbers. [🕮](https://nbcss.github.io/create-factory-controller/manual/en/arithmetic-tube.html)

This mod does **not**:

- Manage an external wall of factory gauges.

## Bundled Mods
The following mods are bundled in Factory Controller mod release.

Create: Higher Logistics Patch
- Fix number of logistics related bugs in Create.

Create: Logistics Control
- Filter Link: for dynamically set filter to blocks when unpack package.

## Mod Compatibility

This mod replicates the logic of the vanilla factory gauge system. It is unlikely to conflict with other mods that modifies vanilla gauge behaviour, but it cannot also receive their enhancements, unless explicit support was made.

Explicit support is also required for items added by other mods to be placeable in a factory controller. See [supported components](https://nbcss.github.io/create-factory-controller/manual/en/components.html). Notably, Create: Extra Gauges can coexist in a game installation, but the extra gauges may not be placed in factory controllers.

See also:

- [Fluid Transport](https://nbcss.github.io/create-factory-controller/manual/en/factory-gauge.html#fluid)
- [Production Orders](https://nbcss.github.io/create-factory-controller/manual/en/production-orders.html#mod-compat)
- [ComputerCraft (CC: Tweaked) Integration](https://nbcss.github.io/create-factory-controller/javadoc/io/github/nbcss/createfactorycontroller/content/compat/computercraft/package-summary.html)

## Dependencies

| Dependency              | Version  |
|-------------------------|----------|
| Minecraft               | 1.21.1   |
| NeoForge                | 21.1.227 |
| Create                  | 6.0.10   |
| Deployer (Recommended)  | 1.0.0    |

## Contributing

- Game translation: https://crowdin.com/project/createfactorycontroller
- Documentation translation: https://weblate.fiveyellowmice.com/engage/create-factory-controller/

## Credits

Graphics & documentation:

- [FiveYellowMice](https://github.com/FiveYellowMice)

Translations:

- Russian: Makisk
- Polish: Makisk
- Franch: totof-prod

<details>
  <summary>Sound assets</summary>
  <ul>
    <li>Winding Noise - Music Box by charcrone -- https://freesound.org/s/347035/ -- License: Creative Commons 0</li>
    <li>Pocket watch. Clicking open and closed, chain noise and picking up by JarredKarp -- https://freesound.org/s/490968/ -- License: Attribution NonCommercial 4.0</li>
  </ul>
</details>

## AI Disclosure

<details>
<summary>AI Disclosure</summary>
<p>AI has been used in this project for documentation, debugging, solution improvement and minor code implementation. All AI's involvement are closely reviewed, and code architecture design, complex code implementations and all graphics assets are still produced by me and my friend.</p>
</details>
