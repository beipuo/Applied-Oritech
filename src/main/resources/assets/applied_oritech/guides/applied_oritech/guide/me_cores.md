---
navigation:
  title: ME Machine Cores
  parent: index.md
  position: 10
item_ids:
  - applied_oritech:me_pattern_core
  - applied_oritech:me_interface_core
  - applied_oritech:me_extended_pattern_core
  - applied_oritech:me_extended_interface_core
---
# ME Machine Cores
ME machine cores replace an Oritech machine core in a multiblock machine. They provide the same core quality as an Enhanced Machine Core and also act as an ME pattern provider or ME interface for the machine they belong to. No ME Dock is needed.
## ME Pattern Core
<ItemImage id="applied_oritech:me_pattern_core" scale="4" />
Works like the ME Pattern Provider Addon: insert processing patterns, and the network uses the machine for autocrafting. Ingredients go to the machine's input slots.
## ME Interface Core
<ItemImage id="applied_oritech:me_interface_core" scale="4" />
Works like the ME Interface Addon: configure resources to stock, and the core keeps the machine supplied from the network.
## ExtendedAE Versions
<ItemImage id="applied_oritech:me_extended_pattern_core" scale="4" />
<ItemImage id="applied_oritech:me_extended_interface_core" scale="4" />
With ExtendedAE installed, the extended cores offer 36 pattern slots or 36 configuration slots.
## Connecting
1. Place the core at a machine core position and let the machine form.
2. Once the machine has formed, connect an ME cable or ME device to any face of the core. Each core uses one channel.
3. With an empty hand, right-click any face of a formed core to open its ME menu (pattern provider or interface, or the ExtendedAE versions). An unformed core behaves like a normal Oritech machine core.
Before the machine forms, the core has no ME connection. Automatic output return works the same as on addons and can be toggled in the core's menu. Jade shows the network state, channel, return setting and owning machine.
Breaking a core drops its stored contents, patterns and cards.
