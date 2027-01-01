# Changelog

## 5.0.227
**New: hunting session**
- Window while you hunt: coins/h, shards/h and what you caught. It opens with your second catch and hides during slayer quests (counting goes on)
- Shows how far the attribute of your last shard is from its next level and about how long that takes. As soon as you have enough shards you get a message that opens your Hunting Box
- New **Session** tab in the Hunting menu, with pause, reset and history like the other sessions. Bought and fused shards don't count
- Shards now have a price in every session and drop list

**Fixed after Hypixel's last changes**
- Gold Mine is called Golemforge now: its fairy souls, mining marks and the quiz question work again
- Fossil solver: Claw and Helix don't exist anymore and no longer distort the chances
- Corpse profit: no key cost when your Resourceful perk saves the key
- Chest value works in Rift Storage, and the quiz knows the fairy souls of the newer islands
- Hunting menu: an attribute SkyNet only knew from chat was listed as level 0 and ready

## 5.0.226
**Fix: Hypixel's new texts and symbols**

Hypixel replaced most of its symbols and reworded several lines, and SkyNet was still looking for the old ones. Working again:
- Slayer: your own boss. The line above it now reads "Name's SLAYER BOSS". Boss mark, boss bar, timer and the Blaze helper are back, and the boss bar uses the real maximum health from the name tag
- Slayer: two bosses right next to each other no longer swap their owner. In the Rift, where bosses have no owner line, the closest one is yours and stays yours when another player's boss comes closer
- Fishing: good, great and outstanding catches are counted again, and outstanding catches start their roll. A double trophy fish ("x2") counts twice
- Your area on the scoreboard, which Kuudra, Crimson Isle, the warp menu, mining marks and the Rift effigies need
- Garden: pests, and Copper, which is now called Brass
- Dungeons: health in the Blaze puzzle

**Improved**
- Hunting helper: shards from charms, catches, loot share, captures and floor drops are added right away. Before, only shards you sent to the box yourself counted
- Boss bar: shows "Slain" and your kill time after a kill instead of "Progress unknown"
- Commands SkyNet sends for you never contain color codes anymore, Hypixel kicks you for those
- Pet display: pets of the red rarity get their own color

## 5.0.225
**New: hunting helper for attributes and shards**
- A panel next to your Attribute Menu and Hunting Box shows what every attribute needs for its next level or for level 10, cheapest first. Shards you already have are counted
- Own menu: `/skynethu` or the new **Hunting** tab in every SkyNet menu. Progress of all attributes, cost to max everything, search, and the lists Ready, To buy, Spare and MAX. Pick an attribute to see its effect and the price of every level
- Ready attributes get a green frame, shards you no longer need a yellow one, with what they are worth
- Click searches the shard on the Bazaar, shift-click pins an attribute to the top, right-click hides it. Prices for instant buy or buy orders
- Open every page of the Attribute Menu and your Hunting Box once. SkyNet remembers them per profile and follows your level ups, new shards and fusions from the chat
- The panel can be moved and resized in the overlay editor. `/skynethu dump` writes a debug file if something is read wrong

**Fixes**
- Mining, farming, fishing and foraging drops written as "RARE DROP! (Item)" without Magic Find were not counted
- The tab bar of the menus uses the full width when it does not fit next to the logo

## 5.0.224
**Fix: wrong accessory prices**
- Ender Artifact, Wither Artifact and 13 other accessories were listed with a trade that only exists on Stranded profiles, so they looked far too cheap. They now use the real Auction House price
- Everything built on top of them is correct too: Ender Relic, Wither Relic, Seal of the Family, Blood God Sigil, Potato Ring
- Accessories you cannot buy now tell you where they come from, for example the Dungeon Hub races. A click opens their wiki page
- NPC offers: the click used to open the Auction House, where the item is often much more expensive. It now opens the wiki page of the NPC, and the entry shows what the NPC requires
- NPCs that are only there during an event (Spooky Festival, New Year, Jerry's Workshop ...): while the event is not running, the Auction House price counts. The NPC offer is still shown as an alternative
- Wiki lookup (`F4` and the search): opens the SkyBlock wiki at its new address. It moved away from Fandom in April 2026

## 5.0.223
**Fix: the accessory helper did not read your bag**
- Accessory Bags with more than one page were not recognized at all, because Hypixel writes the page number in front of the title: "(1/3) Accessory Bag". The panel now shows up on every page. Flip through all pages once
- Same fix for the Pets menu (active pet, heads and levels were only read with a single page) and for the highlighted quick navigation tab
- Hunting Box: the marks for attributes with enough shards for the next level now recognize the current menu text
- Party: two drops in the same second are now both sent to the party. Before, Hypixel rejected the second message and that roll was missing for the others
- "RNG drop saved" no longer appears for every ordinary drop, only for drops at or above your spin rarity
- Crystal Nucleus: the chat message tells you when a run was your new best time

## 5.0.222
**New: accessory helper**
- Open your Accessory Bag: a panel next to it lists the accessories you still miss, possible upgrades and recombobulators, sorted by price per MP (Magical Power)
- If you own a higher tier, lower tiers are never suggested. Leftover lower tiers in your bag bring nothing and get a red frame
- Every entry shows the MP you gain, the cheapest way to get it (Auction House, Bazaar, crafting, NPC) and what it costs. Parts you already own are not charged again
- Click opens the Auction House, Bazaar or recipe, right-click hides an entry. The panel can be moved and resized in the overlay editor
- New menu with search, sorting and all tiers of every accessory: `/skynetac` or the "Accessories" tab in every SkyNet menu
- SkyNet reads the bag from your screen, nothing is requested for it. Open every page once, after that it is remembered per profile
- The accessory list on the profile page uses the same calculation. It shows one entry per accessory instead of one per tier. Before, some tiers were missing and crafting or NPC prices were not considered

## 5.0.221
**Slayer: session kills reset properly**
- Resetting the session now also sets the session kills to 0, no matter if you use the button, the hotkey, the menu or a command. The saved cocoon costs start over too
- Session kills count per slayer: switch to another slayer and it starts at 0, switch back and it goes on. Profit and time still cover the whole session
- `/skynets reset` now resets the whole session. Before, bosses/h and the average per boss were wrong after it
- Fixed: slayer XP/h was wrong after switching the slayer, and a boss killed while the session was paused still counted in the overlay
- Fixed: the chat message about a cocooned boss was in German
- Fixed: if fresh profile data could not be loaded, older data was shown as "just now". It now says "age unknown"

## 5.0.220
**Player profiles are only loaded when you ask for them**
- SkyNet loads a player profile when you open a page that needs it, look up a player or click "reload", and keeps it for 6 hours. Pages that stay open no longer reload on their own. The button shows how old the values are
- Slayer XP above heads: SkyNet no longer looks up the players near you. You see your own XP and that of party members who have SkyNet
- Progress: the page now only records the value of your portfolio. Coins, skills and levels from your profile are no longer saved over time. The points you already have stay in your file. The savings goal still shows what is missing, but no longer guesses the days
- If you switch your SkyBlock profile, the next page you open loads the new one
- Fixed: when loading a profile failed, SkyNet asked again and again, and old values looked up to date
- Fixed: a portfolio point could be saved while prices were still loading
- Fixed: in narrower windows the Item-Finder had no reload button

## 5.0.219
**Weekly Slayer Contest: SkyNet now counts your bosses itself**
- Your points come from the bosses SkyNet sees you finish. For the contest, no player profiles are requested anymore
- Your own points go up with the kill. Others see them within 15 minutes, and the bottom line of the window tells you when they were last sent
- Bosses SkyNet already saw this week are included. If you play on several PCs or instances, they are added up
- You need 5.0.219 or newer to take part. Older versions show an empty ranking
- Fixed: last week's result could still change while you were playing
- Fixed: in small windows, or in Full HD with the GUI scale on "Auto", the ranking did not fit and was not shown

## 5.0.218
**Experimentation Table: solvers rebuilt**
- Chronomatron: if the timer started together with the last color of a round, SkyNet missed that color, and from then on most marks were wrong or gone. Fixed. It now also copes with lag, fast clicks and colors that are still glowing from the round before
- Chronomatron: a color that comes up several times in a row shows "x2", "x3" and so on
- Chronomatron and Ultrasequencer no longer depend on which item shows the timer
- The progress (for example 3/7) is now next to "Inventory" instead of behind the quick-nav tabs
- New: `config/skynet-experiments-log.txt` holds your last game of each kind. If something is marked wrong, attach it to your report. The file stays on your PC

**Socials button in the main menu**
- Next to "Live": links to GitHub, Discord and Modrinth. Click opens the page, right click copies the link
- Fixed: in small windows or with the UI size "Large", the last menu entries were hidden behind the cards at the bottom

## 5.0.217
- Mini spin: the item you got stays hidden in your hotbar until the spin is over, so it no longer gives the result away. The slot shows what was in it before. The same goes for fishing drops while their scene runs. Only the display changes, nothing is moved in your inventory
- Slayer analysis: if your last drop of a rarity is older than the last 500 bosses, the bad-luck meter now shows an estimate, marked with ≈. Before, it showed a minimum that was far too low. From the next drop on it is counted exactly
- Slayer analysis: a cocooned boss that gave you the drop is no longer counted as a boss without a drop
- Fixed: your whole hotbar disappeared while a party member's drop was waiting for its spin
- Fixed: with auto-close set to 1 or 2 seconds, the big reveal after a mini spin never showed

## 5.0.216
**SN symbol in the tab list**
- The symbol of SkyNet players is now also in the tab list, for everyone in your lobby with 5.0.216 or newer
- Your own name in the tab list has it too. When you see it there, others can see it on you
- For the tab list, a hash of your name is now sent as well, in addition to the hash of your player ID. Anyone who knows your name can check whether you use SkyNet
- The symbol is now always on: `/skynet users off`, the setting and the button in the chat are gone. If you had turned it off, it is on again. The game tells you once what is sent before it sends anything
- Fixed: after a dropped connection the list of SkyNet players could stop updating until a restart

## 5.0.215
**New: see who else uses SkyNet**
- Other players who use SkyNet get a small SN symbol in front of the name above their head. They need 5.0.215 or newer
- `/skynet users` lists the SkyNet players around you and how many were seen in the last 12 hours
- What is sent: a hash of your player ID, through ntfy.sh. No name and no lobby, but anyone who knows your player ID can check whether you use SkyNet. It is on by default. The game tells you once before anything is sent, and `/skynet users off` hides your symbol for others and theirs for you
- The README now has a table with everything SkyNet shares and how to turn it off

## 5.0.214
- Removed the item pickup log: the "+1 Item" list no longer shows up when something lands in your inventory. Its setting and its entry in the overlay editor are gone too
- Drop animations: no more "+1" text when the drop lands in the inventory
- SkyNet Wrapped: your character faces you instead of showing its back, and heads among the top drops stay inside their frame

## 5.0.213
- 3D items: if a picture loads slowly, the item now switches to the right picture as soon as it is there. Before, the plain Minecraft item stayed until the next start (drop animations, trophies, SkyNet Wrapped)
- SkyNet Wrapped: a page that runs into an error is skipped instead of crashing the game
- Drop clips: the texts now say which drops are saved (from RNGesus rarity on, adjustable in the settings)

## 5.0.212
**New: SkyNet Wrapped (`/skynet wrapped`)**
- Your SkyBlock recap as an animated story: how many drops and what they were worth, your best drop, the three items that paid the bills, slayer bosses, Diana, fishing and dungeons, your lucky hour and best day, and a title made for you
- "You were luckier than 62 of 100 players": compares your slayer drops with the wiki chances, your bosses and your Magic Find. The page appears once the mod has seen your Magic Find in a slayer drop message
- `C` or "Copy as image" copies a page, ready to paste into Discord
- Only shows what the mod has counted itself. Nothing is uploaded

**New: drop clips (`/skynet clips`)**
- The animation of your best drops is saved as a GIF: slayer spins and reveals, Diana, dungeons, fishing, Crystal Hollows
- The chat message copies the clip, opens it or opens the folder. Clips stay below 10 MB, so they fit into Discord without Nitro
- `/skynet clips test` records one right away. Settings: on/off and from which rarity on (default: RNGesus). The newest 50 clips are kept

## 5.0.211
**Windows no longer cover each other**
- Bazaar, Mining, Fishing, Foraging, Farming, Garden, Commissions, Crimson Isle, Hoppity and Rift move next to or below the Slayer, Diana and Money windows, the music player, the Crystal Hollows map and the dungeon map
- Only as long as you never moved the window yourself. Windows you placed stay exactly where they are

**Fix**
- Slayer: the test spin did nothing when it picked a Summoning Eye

## 5.0.210
**Faster**
- The mod does much less work per frame. Measured in game on 26.4.1 (old → new, per frame): open chest 1.10 → 0.13 ms, Diana window and markers 0.28 → 0.09 ms, fishing menu 1.64 → 0.25 ms, foraging menu 1.04 → 0.11 ms, warp map 0.86 → 0.30 ms, trophy hall 0.43 → 0.06 ms, Titanoboa animation 1.51 → 0.48 ms
- World markers, status bars, info windows, quick navigation and menu backgrounds are drawn in one piece instead of hundreds of small ones
- Settings, statistics and logs are written in the background, so a dug burrow or a drop no longer causes a small stutter
- Less memory: islands you left and menus you closed are no longer kept

**Fixes**
- Music: rewinding and restarting a song works for MP3 streams too (SoundCloud), it was ignored before
- Music menu: the module tabs fit into the window, "Stats" was cut off
- 26.4: the path to the blood room and the glow on the blood door stay until you enter the blood room
- Stats: best contest crops no longer says "of 10", there are more crops now
- Museum helper, fishing and mining menu: the remaining German texts are translated

## 5.0.209
**New: auction helper**
- Manage Auctions: a panel with all your auctions, compared with the lowest BIN. Undercut items get a red frame, sold ones a green frame, plus the coins waiting to be collected
- Create BIN Auction: lowest BIN, 1 day median, sales per day, the price to be the cheapest, and what you get after fees
- Chat alert when one of your BINs is undercut (only for items without upgrades, because the lowest BIN ignores stars, enchants and pet levels)
- `/skynet auctions`: open and sold auctions, sales today and in the last 7 days, your best sellers
- Both parts can be turned off in SkyNet Settings

**Fixes**
- Fairy Souls, Enigma Souls and relics: the "left" number only counts the current island now
- Waypoints from chat no longer vanish right away after you changed islands
- Container value: shards and books with several enchants are included
- `/skynet profil <name>` and `/skynet profile <name>` open the profile of a player
- Drops with a comma in the amount (1,024x) are counted correctly
- Inventory & QoL settings are saved regularly, so a crash no longer loses the last change

## 5.0.208
**Music**
- The settings page can be scrolled: in 16:9 windows the lower half was hidden behind the player bar
- SoundCloud: fixed up to 20 seconds of silence at the end of a song
- Spotify: pausing keeps the right position, and after a rate limit the mod waits 30 seconds instead of asking on

**Animations**
- Fishing: a second rare drop no longer cuts off the running animation, it plays right after it
- Spins: beat sounds play exactly once, no matter how many FPS you have
- Trophies turn on their own again, and the background particles in the menus move smoothly
- Slayer contest: the confetti works, and switching between this week and last week no longer shows a wrong gain

## 5.0.207
**Experiments**
- Superpairs solver works again: covered cards are recognised, so uncovered items stay visible and pairs are marked
- Different enchanted books no longer count as a pair, the enchantment is compared
- "?" no longer shows up as a reward in the Experiments menu, also for old runs

**Fixes**
- Mining: Glacite Powder from corpses was counted twice when the powder widget is in the tab list
- Pet display: if you own the same pet more than once, the icon of the active one is used, and the pets menu no longer saves the settings over and over
- Booster Cookie warning from chat is remembered after a restart

## 5.0.206
**Diana**
- Fixed a crash that made the mod skip the next arrow after digging a burrow, so no guess showed up
- With several chains at once, the hit rate only compares a guess with the burrow it belongs to

**FPS**
- Lines, boxes and tracers for Diana burrows and slayer mobs are drawn in one piece instead of up to hundreds of small ones
- The Diana window no longer sorts your whole drop history every frame

**Fixes**
- Storage preview: a page is no longer remembered as empty when its items load late
- Slayer: after a failed quest with a cocooned boss, the next paid boss is no longer counted as free
- Item cooldowns: items with two abilities now show the time of the right click ability
- Museum, storage and money data: an unreadable file is backed up instead of being overwritten

## 5.0.205

**Faster menus and HUD**
- Panels, buttons, frames and gradients are now drawn in one piece instead of line by line. Same look, less work every frame, above all in inventories with the quick tabs and in the SkyNet menus

## 5.0.204
**Share Diana drops with your party**
- New switch in the Diana menu under Sharing (party): your Diana drops go to party chat and everyone with SkyNet sees your roll in a small window, just like slayer drops. Off by default
- Works both ways: one does Diana, the other slayers, and you see each other's rolls. Members need this version for the Diana look, older ones show it as a slayer roll

**Trophy hall**
- New: your best drops from slayers, dungeons, Diana, fishing and the skills stand on pedestals as 3D models, each in the light of its rarity
- Scroll, arrow keys or a click to walk along, drag the item to turn it. Below: how often you got it, what it is worth and when it last dropped
- Open it with `/skynet trophies` or from the stats menu

## 5.0.203
**Diana**
- Dug burrows no longer come back or stay on screen: Hypixel sends a few more particles after digging, those are ignored now. The block you clicked with the spade decides which burrow is gone
- Every guess knows its place in the chain ("Guess 4/10") and disappears with exactly that burrow, no matter how far off it was
- Several chains at once: digging in one chain no longer removes the guess of the other
- `diana-log.txt` now also lists every dug burrow, helpful for bug reports

**Teleport Maze**
- New solver without the FPS drops: marks are real boxes in the world now, the old screen drawing and the constant block search are gone
- More exact: position and view direction are read straight from the teleport itself, and every jump narrows the answer down
- Green is the right pad, yellow the ones still possible, red the used ones in your cell. A blue pad shows the way when you already know how to get there
- All other dungeon lines (doors, paths, secrets, puzzles) are drawn with far less work too

**Dungeons**
- Bonzo Shard, Scarf Shard and all other shards are recognized in reward chests and count towards the chest profit, the drop tracker and the gamble animation
- Croesus: open a run and every chest shows its profit right on the icon, the best one has a golden frame. The tooltip lists worth and cost
- A drop you rolled now flies into its reward chest instead of your inventory, with the price for opening it
- Floor 2: the Recombobulator 3000 is the golden drop now, the Adaptive Blade is RNGESUS
- Fixed: Master Mode runs in Croesus used the loot table of the normal floor

**Session history**
- New: every session of 3 minutes and more is kept, also after a restart. Coins per day as a chart, the average and best hour of each method, and a list with the course of every session
- Open it with `/skynet history`, from the stats menu or the History button in the session menus
- With the chat open, session windows show how the running session compares to your average

**Bug report**
- New: `/skynet report` saves versions, errors, game messages and the Diana log in one file you can drop into Discord. Player names, player chat, ids and paths are taken out, nothing is sent

## 5.0.202
**Pause and reset sessions**
- Mining, Farming, Foraging, Fishing, Slayer, Zealot, Diana and Money sessions can be paused. Time, items, kills and coins during a pause don't count, lifetime stats still do
- Open the chat and every session window on screen shows a Pause and a Reset button
- Both are also at the bottom of the menus, as two new keys (Options > Controls, not bound by default) and as `/skynet session pause` and `/skynet session reset`
- A paused window stays on screen and says so, until you leave the island
- Resetting a session now also clears its drop list

## 5.0.201
**Fixed**
- Teleport preview: the purple landing box no longer hangs in mid-air. It is only shown when Instant Transmission ends on solid ground

## 5.0.200
**Waypoints**
- Coordinates that other players write in chat are shown as a waypoint for two minutes, with the text behind them or their name
- Your own waypoints per island: `/skynet waypoint add <name>`, `remove` (the nearest one), `list`, and `clear` for the ones from chat

**Menus**
- Century Raffle: open tasks and unopened prizes are marked
- Hunting Box: attributes you have enough shards for are green, red if you don't meet the requirement yet

**Fixed**
- Messages from players with an emblem in front of their rank were treated as game messages, so they could trigger alerts and counters

## 5.0.199
**Dungeons**
- F7/M7 Goldor phase: open terminals, devices and levers of your section are marked and disappear once someone did them
- Help for all four devices: Simon Says order, levers still off, arrow turns left, targets already hit
- F3/M3: health of the Guardians in large text, countdown for the Fire Freeze Staff
- Croesus: untouched runs are green, started ones yellow, empty ones dark. Salvage: dungeon items worth less than 100k are marked

**Chocolate Factory**
- The best upgrade is framed (yellow, green if you can afford it). The tooltip shows how long it takes to pay off and when you can afford it
- Stray rabbits are framed and play a sound, and you get a message when your Time Tower runs out
- During Hoppity's Hunt, eggs you haven't found yet are marked when they are near you

**Galatea and Torrhus Canyon**
- Hidden mobs are marked: Hideonleaf, Shellwise, Coralot, Invisibug, Hideonsun, Blue Jay
- Lushlilacs, Sea Lumies (from 3 per block, adjustable), Ruby Veilshrooms, full bee nests and finds on the ground are marked
- Both temple puzzles: how often to turn each plate, and the button order
- Tune Frequency: shows how often to left or right click color, speed and pitch
- Phantoms are muted

**Fishing**
- Warning when too many of your sea creatures are alive (10, adjustable) and about a minute before the oldest one despawns

**Other islands**
- Fairy Souls, Enigma Souls and Relics as waypoints, found ones are remembered per profile. Off by default: "Soul waypoints" in the settings
- The End: Ender Nodes are marked, Endermen are muted
- Farming Islands: Trevor's animals, the Treasure Hunter's treasure, glowing mushrooms and what the Hungry Hiker wants
- Rift: invisible paths in the Mirrorverse, missing effigies in Stillgore Château
- Carnival: yellow fish, zombies colored by points and lit lamps are marked
- Great Spook: the answer to Quick Maths, one click puts it into your chat

**Items**
- Builder's Wand and Ruler: the blocks that will be placed or removed are shown. Pickobulus: the blocks it hits, once it is ready
- Etherwarp: the block you land on is framed while sneaking, red if there is no room. Instant Transmission shows where you end up

**Menus**
- Bits Shop: coins per Bit in the tooltip
- Bazaar: type `max` on the sign for the largest amount, also in sums like `max/2`
- Unclaimed Slayer level rewards, and dungeon junk at Ophelia and in the Booster Cookie menu are marked
- Bazaar: Ctrl + click on Cancel Order copies the missing amount for your next order

Not tested on Hypixel yet. Everything can be turned off in the settings

## 5.0.198
**Mining**
- Fossil solver: the Fossil Excavator shows the chance of every tile and frames the best one
- Commission locations in the Dwarven Mines and Glacite Tunnels, and the emissaries once a commission is done
- Corpses in the Mineshaft are marked as soon as you see them, with a button to share them in party chat. Shared ones are marked too
- Treasure chests in the Crystal Hollows are marked, with the point to aim at for the lock
- Carpets in the Dwarven Mines are marked
- [CALL] button for Queen Mismyla after a commission and for calls with a bad signal

**Crimson Isle**
- Dojo helpers for all seven tests: which zombie to hit or leave, the right sword, when to shoot the wool, where to look, holes in the walls and where fireballs land
- Kuudra: supplies, fuel, Ballista parts, safe spots, pearl targets and Kuudra itself are marked. Warnings when the floor below you turns dangerous and when you run out of Toxic Arrow Poison
- Not tested on Hypixel yet

**Accessories:** Magical Power is now counted correctly for upgrades (only the gain, and only the best of each line). New: which items are worth a Recombobulator, and the cheapest way to +50 Magical Power

**Reminders**
- Forge slots tell you when they are done, on every island and after a restart
- Warning before your Booster Cookie or God Potion runs out

**Menus**
- Calculator in input signs, e.g. `3*64` or `1.5m+5%`. Enter closes the sign
- Wardrobe: the hotbar keys 1-9 put on an outfit
- Auction House: New Year Cakes you don't have yet are green, the others red. Open your Cake Bag once so SkyNet knows them
- Anvil: matching books in your inventory are marked green
- Tooltips show times like "Starts in: 3d 2h" as a date, and the age of items that evolve over time

**Chat:** Autopet messages (the pet window shows them), Bazaar steps like "Putting goods in escrow...", "Warping..." and slayer healing are hidden. Sweep details can be hidden too. Each can be turned off in the settings

## 5.0.197
**Diana burrow guesses rebuilt from scratch**
- The arrow is now measured from all of its points, also when it arrives before the chat message or some points are missing. Wrong guesses from a half-read arrow are gone: if it can't be read safely, there is no guess
- Arrow and echo are combined continuously, using grass spots in the Hub it has already seen
- Right-clicking again no longer throws away the echo, and a guess only disappears when its own burrow was found
- Not tested on Hypixel yet, because Diana isn't mayor right now

**Crystal Hollows waypoints**
- Entering an area (Mines of Divan, Jungle Temple, Fairy Grotto, ...) sets its waypoint right away
- New Wishing Compass solver: use it twice at least 8 blocks apart and the target gets a waypoint, with the possible error in blocks. More uses make it more precise. Not tested on Hypixel yet
- Waypoints are shared with other SkyNet players in the same lobby. Only place, coordinates and the lobby's start time are sent through ntfy.sh, never your name. Turn it off in the Crystal Hollows menu

**Minecraft 26.4.1:** the 26.4 jar is up to date again and now comes with every release, including the new 3D warp map

## 5.0.196
**Warp map: all islands rebuilt in detailed 3D.** All 19 islands are new models after their current in-game look, e.g. the new Hub, Galatea, Torrhus Canyon or Backwater Bayou
- Real sunlight and shadows, glowing lava, lamps and crystals
- The island under your mouse comes closer and turns in real 3D, with moving water, lava, mill and water wheels
- Smoke, embers, falling leaves and snow
- Mining islands and the Dungeon Hub are cut open so you can see inside
- Lotus Atoll is a free interpretation of its theme for now
- For 26.2 and 26.3; 26.4 stays on 5.0.195 for now

## 5.0.195
- Slayer: the boss bar no longer gets stuck on "Boss incoming" when mobs that don't count for the quest (e.g. Diana) give Combat XP
- Slayer: the stats window moves aside when the Diana window is in the same place
- Slayer: windows and boss bar were invisible at GUI scale 3 or higher

## 5.0.194
- Long texts now also scroll in the Bazaar, Mining, Farming, Fishing, Foraging and Experiments menus
- Diana menu: selections no longer run over the edge
- Warp map: corrected the right-click hint on islands with a single spot

## 5.0.193
**New: Warp map.** All SkyBlock islands as little floating block worlds. Open it with `/skynet warp`, with a key of your choice, or just with `/warp`: it replaces Hypixel's Fast Travel menu (can be switched off in SkyNet Settings)
- Left-click an island to warp, right-click it to pick from all its spots (50 in total, e.g. Dragontail, Critter Safari, Glowing Mushroom Cave)
- Search by typing, also with short names and typos; Enter warps
- Star your favorites and use the keys 1-9
- Shows the island you are on, "Hypixel menu" still opens the original

**Fixed (beta reports)**
- SkyNet overlays and shortcut buttons no longer draw over menus of other mods (e.g. Modern Warp Menu)
- Enchanted books with several enchantments show the sum of their bazaar prices; items nobody sells right now say "no offers" instead of showing nothing
- Menu texts no longer run over the edge, and descriptions that are too long scroll so you can read all of them
- 26.3: some default keys in the Dungeon module were wrong in 5.0.192

26.4.1 is still a test build: SkyBlock-only features are not confirmed on Hypixel yet.

## 5.0.192
**Now also for Minecraft 26.4.1** (test build): `SkyNet-5.0.192+26.4.jar` has all features up to this version, including `/skynet search`. Needs Fabric API 0.170.0+26.4.1 and runs without Skyblocker (not available for 26.4 yet). Menus, chests and animations are tested in singleplayer, SkyBlock-only features are not confirmed on Hypixel yet.

- Dungeon chest profit: the panel no longer covers the item tooltip
- Dungeon chest profit: books show their enchantment (e.g. "Ultimate Wise I") instead of "Enchanted Book"

## 5.0.191
**New: `/skynet search`** (also `/skynet help`): one search for everything in SkyNet: every feature, setting, command, overlay, key, menu and SkyBlock item
- Finds things even with typos or half words ("searlots", "chocolat factroy") and by related words: "summoning eye" finds the Zealot tracker
- Settings can be switched on and off right in the results, items show their price and open the wiki
- SkyNet Settings search also understands typos

- Item pickup log no longer spoils gambling drops: new items show up after a short moment, and anything that arrives just before or during a Slayer, Dungeon, Crystal Hollows or Fishing drop animation is left out
- Minion menu: only the real storage slots count toward the value, fuel (e.g. Lava Bucket), upgrades, skins and locked slots never do. Items without an ID are recognized by name
- Minion menu: items and coins per day. Measured from the minion's "Resources Generated" counter once you open it again after 10 minutes, estimated from its action time until then

## 5.0.190
**Big feature update: a brand-new Blaze slayer solver, a Garden window, Kuudra, Hoppity, the Rift and many helpers.**

### Slayer
- **Blaze solver:** one panel under the crosshair tells you the one thing to do next: HIT, RIGHT CLICK, PRESS 2 or PRESS 2 + CLICK. A crystal in the middle shows the shield color and the hits left, both daggers show their key and active side
- Quazii and Typhoeus are read separately, the panel follows the one you look at. Boss and demons are outlined in their shield color
- Fire Pillar: beam, arrow, countdown and hits left. Warning before the Fire Pits (T3 and T4)
- Brackets around the crosshair show right (green), switch first (yellow) or wrong hit (red), the needed hotbar slot is framed, each shield color has its own sound
- After the fight: grade, wrong hits and dagger swaps. The "Strike using the ..." messages are hidden
- **Vampire solver:** Steak Stake moment, Holy Ice countdown for Twinclaws, and where to stand during Mania

### Garden
- Window with visitors, next visitor, Copper, Jacob's Contest crops and Composter
- Visitor menu: cost, profit and coins per Copper next to the offer, plus a shopping list for all visitors
- Alerts: new visitor, full queue, Composter stopped

### Crimson Isle (new part)
- Kuudra: time per phase with personal bests, supplies and ballista progress, summary after the run
- Kuudra chests: loot value minus the price of the key
- Dojo menu: total points, belt and the test with the most to gain
- Ashfang: countdown until the blazes return
- Trophy Fish: session counter and missing tiers, reads Odger's menu

### Hoppity & Rift (new part)
- Hoppity's Hunt: which of the six eggs you still have to find and when the next one appears. Also in the event calendar with alarm
- Chocolate Factory: estimated chocolate, chocolate per second and Time Tower charges
- Rift: time left with warnings at 60 and 20 seconds, Motes and Motes gained

### Items & menus
- Tooltip: missing and upgradable enchantments (hold Shift for the list)
- Minion menu: value, hopper coins and coins per day since the last collect
- Item pickup log, right click a chat message to copy it (Shift: only that line), option to hide damage numbers

### Skills
- Fishing Hotspots: beam with bonus and distance, alert when it fades
- Mining window: progress to the guaranteed Glacite Mineshaft

Everything can be turned off in SkyNet Settings and moved with `/skynet overlay`. Solvers only show, they never click for you.

## 5.0.189
- Museum helper: items Hypixel credits through a higher tier (e.g. Wand of Healing after donating Wand of Restoration) count as donated and leave the missing list
- "Open Profile" button is drawn below item tooltips instead of covering them

## 5.0.188
**The dungeon gambling animations are rebuilt in 3D**, on the same stage as Slayer and Fishing.
- Every floor has its own detailed boss room: Bonzo's circus, Scarf's crypt, the Professor's lab, Thorn's forest, Livid's arena, Sadan's terracotta tomb and Necron's throne hall
- The bosses stand in the scene and look like they do in SkyBlock: Bonzo, Scarf, The Professor, Livid, Sadan and the Terracottas with their original skins, Thorn as a Ghast, Necron as a Wither, each with a name tag
- The drop is a real 3D model that flies out of the boss attack, the old card is gone
- The story of each animation is unchanged

## 5.0.187
**Bugfix update, mostly for dungeons.** Checked against chat logs of real dungeon runs.
- Quiz (Blessing of Time): the number of minions and Fairy Souls is now looked up live, so new minions or souls no longer break the solver. Current values: 69 minions, 295 Fairy Souls
- Quiz: long questions that Hypixel splits into two chat lines are recognized ("...who sells stained glass?")
- Quiz: only answers that are really offered are shown. If there is no reliable answer, SkyNet says so and saves the question to `config/skynet/quiz-unknown.txt`
- Three Weirdos: the sentence "At least one of them is lying, and the reward is not in ...'s chest!" is recognized, the solver stayed silent there
- Livid: no more wrong "Hockey Livid" call at the start of the fight
- F7 and M7 drops: Implosion, Shadow Warp and Wither Shield are GOLDEN, Wither Chestplate and Auto Recombobulator 3000 are RNGESUS, Storm/Maxor/Goldor the Fish are VERY RARE
- M7 drops: Thunderlord VII is CRAZY RARE
- Dungeon gambling: enchanted books are recognized by their enchantment, so One For All, Soul Eater, Thunderlord VII and others count as drops
- Run summary: the "Defeated ..." line is no longer counted as a death

## 5.0.186
- Museum helper: a donation is picked up from chat right away, so the panel updates without reopening the page
- Museum helper has its own "Museum" group in the overlay editor

## 5.0.185
- Museum helper: donated items are recognized with reforge and stars (e.g. "Heroic Aspect of the Void ✪✪✪"), plus the Vanquisher set
- Museum helper panel also shows in the main "Your Museum" menu

## 5.0.184
- Museum helper panel is now in the overlay editor (`/skynet overlay` or the overlay hotkey): move, resize or hide it like every other overlay

## 5.0.183
- New hotkey "Open SkyNet overlay editor" (unbound by default, set it under Options > Controls > SkyNet): opens the editor to move, resize and hide all overlays, same as `/skynet overlay`

## 5.0.182
- Museum helper: recognizes armor sets shown under other names (Armor of Divan, Perfect Armor - Tier XII, Monster Hunter/Raider, Challenger, Diver, Fig, Gemstone, Growth, Lava Sea Creature, Sponge, Thunder, Vanquished)
- `/skynetmuseum dump` now saves every museum page of the session plus all entries never recognized

## 5.0.181
- Museum helper: the panel and the slot frames are now drawn below item tooltips instead of covering them

## 5.0.180
- Museum helper: the panel now only shows in the real Museum menu, not in the wardrobe, storage or the Auction House
- `/skynetmuseum dump` now also saves Museum pages whose title does not say Museum, with a line that tells why a page was or was not recognized

## 5.0.179
- **New: Museum helper.** Open the Museum and a panel next to it lists the items you still miss, cheapest first, with price, Museum XP and coins per XP. Armor sets count as the sum of all their pieces
- Missing items on the page get a red frame, the cheapest one a gold frame. SkyNet remembers every page you open, separately for each profile
- `/skynetmuseum` shows the five cheapest missing items in chat, `/skynetmuseum dump` saves the open page to `config/skynet-museum-dump.txt`
- Item heads from the NEU repo now also load without Skyblocker (needed for the coming 26.4 version)

## 5.0.178
- **Available for Minecraft 26.2 and 26.3.** Download the file that ends with your version: `SkyNet-5.0.178+26.2.jar` or `SkyNet-5.0.178+26.3.jar`
- All fishing drop animations are rebuilt in real 3D with the same engine as the new slayer reveals: waving water and lava, weather, light, followers and reacting surroundings. The idea behind every animation stayed the same, it just looks far better
- Great White Shark: the fin circles your bobber and bites three times, then the shark bursts out of the water on your hook, jumps right into your face and snaps
- Wiki Tiki: the three lower heads stand the wrong way round and spin like rollers. If all three turn to you, fire rings burst from the crown and the Tiki Mask is yours
- Titanoboa: you still aim through the sniper scope, now at a sea serpent whose body bursts piece by piece up to the headshot
- Thunder calls three huge bolts, Lord Jawbus strikes with fireballs, a jump and a fire sphere, Plhlegblast makes geysers erupt, Ragnarok slams down with waves of fire, Fiery Scuttler spits lava, Grim Reaper swings its scythe, Phantom Fisher casts its rod and teleports, Yeti throws ice boulders at your boat, Reindrake breathes fire, Blue Ringed Octopus squirts ink in your face, The Loch Emperor shoots arrows, Water Hydra slashes and gets a second hydra, Alligator does death rolls
- If an attempt fails, it fizzles out and the creature escapes
- New sounds that match every action
- Item tooltips now show prices for attribute shards and for enchanted books in Bazaar menus
- Item tooltips have a solid background, so the text stays readable with transparent texture packs (Settings → Inventory & QoL)
- New: `/skynet overlay` opens one editor for every SkyNet overlay. Search the list, switch overlays on or off, drag them anywhere, resize them with the mouse wheel. Health, mana, defense, vitality and overflow can be moved one by one or together (Shift + drag)
- Popups like MINIBOSS! or a rare Sea Creature can be moved and resized there too, as well as alerts and the dungeon run summary

## 5.0.177
- All six slayer drop reveals are rebuilt in real 3D, only the crystal, the altar and the upgrade bar stayed as they were
- The bosses are real models now and look like in SkyBlock: Revenant Horror with armor and scythe, Tarantula Broodfather, Sven Packmaster, Voidgloom Seraph with its beacon, Inferno Demonlord with its blaze rods and Riftstalker Bloodfiend. They rise behind the altar, move, attack and react to every step of the rarity
- Revenant: the flying green arms are gone. Real zombie arms with fingers break through the ground and grab for the crystal, zombies dig themselves out, TNT flies
- Tarantula: spiders crawl, climb down on threads and hatch from egg sacs. Sven: a running wolf pack, ice spikes and snowy spruces. Voidgloom: teleporting endermen, beacons, end crystals with beams. Inferno: fire pillars, blazes and demons. Riftstalker: opening coffins, vampires, bats and blood tentacles
- When the item is revealed, the pillars break and everything around the altar flies towards you

## 5.0.176
- Fixed double counting in Foraging, Mining, Farming and Money: items that get compacted are now taken off again, so 160 Fig Logs and the Enchanted Fig Log made from them no longer count twice. Coins/h was far too high before
- Logs/h, crops/h and items/h count an enchanted item as the 160 items inside it, so compacting doesn't change your rate
- Mining: gemstones from your sacks are recognized now, their names carry a symbol and were skipped. Gems/h counts in Rough (1 Flawed = 80 Rough)
- Items you take out of your sacks with a command no longer count as new
- The Foraging window disappears 45 seconds after your last log and right away when you leave the island. It comes back with your next hit, your session is kept (can be turned off in the menu). The other skill windows no longer follow you to another island either
- Reset a session: open the chat and click "Reset" on the skill window. For Foraging there is also a key in the controls, or `/skynetfo reset`

## 5.0.175
- Drop reveal: head items (Primordial Eye, Judgement Core, dice, shards and many more) are real 3D cubes again and turn with all sides visible. Since 5.0.93 they were only a flat picture
- Runes, slayer dyes, Revenant Shard, Paragon Shard and the Void Conqueror skin now use their original heads, in the reveal and in the spin
- The 3D item now always looks like its icon, with finer edges, and it is loaded before the reveal starts
- Fixed the top side of the bundled heads, it was turned by 180 degrees
- The reveal title now shows the real rarity of the drop (a Crazy Rare drop said PRAY TO RNGESUS in the small view). The rarities themselves are unchanged
- Items with an animated texture (e.g. Ever Regenerating Heart) are animated in 3D too
- If a head skin fails to load, it is tried again instead of staying flat

## 5.0.174
- Minecraft 26.3 is supported. There are now two downloads: `+26.2.jar` and `+26.3.jar`, take the one for your Minecraft version
- New module: SkyNet Foraging (`/skynetfo`, new tab next to Fishing)
- Sweep preview: every log your next hit breaks is colored, also where a thrown axe lands. Pick any color and opacity
- The most efficient block you can hit from where you stand is highlighted, with the number of logs it breaks
- Tree solver (off by default, `/skynetfo solver` or a key): plans the whole tree for your Sweep and numbers the next hits. It follows the technique of each tree (Fig trunk first, Mangrove branches first, Helix beige logs first) and avoids leftovers
- Foraging window with coins/h, logs/h, logs left and hits left, and a menu that shows your tree from the side and how much Sweep you need for one more log per hit
- Sweep is read from the tab list. If it is missing there, turn it on with `/tab` or set it by hand

## 5.0.173
- Crystal Hollows: your commissions with their progress are always shown in the top left corner, no need to hold Tab
- Below them: HotM XP per hour at your current pace and the average time per commission (breaks without progress don't count)
- Move it with `/skynetch comms`, restart the timer with `/skynetch comms reset`, turn it off in the Crystal Hollows menu. Optional in the Dwarven Mines too
- The Bazaar overlay no longer covers the Crystal Hollows minimap

## 5.0.172
- New module: SkyNet Bazaar (`/skynetbz`, new tab next to Money)
- Overlay in the top corner with your open orders: how far each one is filled, whether your price is still the best, and the top 3 flips right now. Can be moved, shrunk to one line per order or turned off
- Undercut alert: message, title and sound when someone undercuts your sell offer or outbids your buy order, with their price and how many items are ahead of you
- Open the chat and click an order in the overlay to go to your orders, the one you clicked is marked. Click a flip to open that item in the Bazaar
- Bazaar menu with all your orders, a flip ranking for your budget (after your own Bazaar tax) and all switches
- In the Bazaar, your orders get a colored frame: green = best price, yellow = matched, red = beaten, gold = filled

## 5.0.171
- SkyNet Window: fullscreen in the browser (YouTube fullscreen button, F or F11) now fills only your frame with the video instead of covering the whole game
- In fullscreen the frame can be smaller than the browser normally allows
- New 16:9 button in `/skynet window` for a video without black bars

## 5.0.170
- New: SkyNet Window (`/skynet window`, Windows only). Draw a frame on the screen (it keeps clear of the crosshair), press F11 and drag your browser into it (or click an open window in the list). It stays on top of Minecraft, also after going back to fullscreen
- It is your real browser window: same login, sound and controls. Open the chat or any menu to free the mouse and click in it
- Drag the window out of Minecraft or press Release to get it back to normal; no pause menu while you use it

## 5.0.169
- Slayer: cocoons are now detected only by the chat line YOU COCOONED YOUR SLAYER BOSS (minibosses never count)

## 5.0.168
- Slayer: minibosses no longer count as cocoons (and no longer make the next boss kill free); new Stats section Cocoon savings (total, avg, rate, per slayer)

## 5.0.167
- Slayer: chained cocoons (a cocooned boss cocooning again) are all counted, each one saves a quest

## 5.0.166
- Slayer: bosses cocooned by The Primordial belt are now tracked; each cocoon saves the cost of a new quest, shown in chat, as a Cocoon tile in the slayer menu (session) and in Stats (total saved)

## 5.0.165
- Slayer HUD and boss bar draw far fewer shapes per frame (merged pixel decorations, lighter profit chart) for better FPS
- Finer performance log for the slayer HUD (config/skynet/perf.txt)

## 5.0.164
- Weekly Slayer Contest: points now double per tier (T1 1 · T2 2 · T3 4 · T4 8 · T5 16), so harder bosses count much more
- New tier display: colored tier badges, a points bar split by tier, a points legend and a breakdown on hover
- More decoration in the contest window (floating sparkles, gold corners)
- Fixed the overlapping title on the RNG drops tab
- Built-in performance log (config/skynet/perf.txt) to track down FPS drops

## 5.0.163
- Weekly Slayer Contest: everyone's points now update properly (fresh profile data instead of cached values)
- Redesigned contest view: rotating light rays and confetti for 1st place, medal podium, your own rank card with the gap to the next place, progress bars and tier chips in the ranking
- "+points" pop when someone scores, live dots for players with live data, your rank shown on every slayer tab

## 5.0.162
- Weekly Slayer Contest: new players show up instantly instead of waiting for the next update, with live points
- Your kills count from the moment you join, even if the ranking update is delayed
- Everyone who takes part is listed, also with 0 points
- Opening the contest window signs you up right away

## 5.0.161
- Weekly Slayer Contest is much faster: while the contest window is open, your own points and the top 10 update live about every minute ("● Live")
- The ranking refreshes every 5 minutes instead of every 30

## 5.0.160
- Weekly Slayer Contest: every SkyNet user now takes part automatically. After your first slayer boss of the day your name is added to the contest (can be turned off in Settings → Slayer → Weekly contest)
- The ranking only lists players who scored points this week (plus yourself)

## 5.0.159
- Weekly Slayer Contest (slayer menu → "★ Weekly Contest"): a weekly leaderboard for every slayer between all participants
  - Points per boss: Tier 1 = 1 up to Tier 5 = 5, counted from the real boss kills in the SkyBlock profile, so nothing can be faked
  - Animated podium for the top 3 with heads, crown and sound, full ranking below with kills per tier
  - Switch between this week and last week (final results); the week resets every Monday 00:00 UTC

## 5.0.158
- Sven Packmaster: Ever Regenerating Heart is now a Crazy Rare drop and Nature Spirit an RNGesus drop (your drop history is updated automatically)

## 5.0.157
- Analysis: odds are now calibrated on your rare drops only, so the forecast for RNGesus and golden drops is more accurate
- Drops SkyNet does not list yet still count in the bad-luck meter (rarity estimated from their chance)
- Analysis tab and session card calculate faster
- Session card: the drops tile counts every item

## 5.0.156
- Session card: one click in the slayer "Session" tab renders a shareable image of your session (drops with icons and values, profit, coins/h, bosses since last drop with bad-luck bars). It is saved to your screenshots folder and copied to the clipboard on Windows, ready to paste into Discord
- New slayer tab "Analysis":
  - Drop forecast: chance, average bosses, average time and the chance to get each drop within the next hour
  - Bad-luck meter: how many players would already have had the drop after as many bosses as you (any drop, Crazy Rare, RNGesus, Golden)
  - Best RNG meter: which drop gains you the most coins per hour when you set the meter on it (XP goals are learned from the RNG meter menu)
  - Slayer comparison: bosses per hour, profit per boss and coins per hour for every slayer, from your own data
- Odds are calibrated on your own drop history, so your Magic Find is included automatically
- Session tab: bad-luck percentage under every "bosses since" value

## 5.0.155
- Chat filter (Settings → Inventory & QoL, each part can be turned off):
  - Hides ability cooldown messages (the cooldown is already shown on the item), Kill Combo messages, "No … Slayer Boss found!" and Bloodfrenzy spam
  - Hides heal messages, Implosion / Molten Wave / Spirit Sceptre damage messages, "There are blocks in the way!" and teleport pad messages
  - Optional: hides the daily Sky Mall, Lottery and Beekeeper buff messages (off by default)
- Compact stash: the 7-line stash reminder becomes one clickable line per stash

## 5.0.154
- "Bosses since last …" now counts without limit: SkyNet remembers your kill count at every drop, so long dry streaks (e.g. 2000 bosses without a golden drop) are shown exactly

## 5.0.153
- Slayer menu: new "Session" tab with a full recap of your current session: active time, kills, drops, drop value, profit, coins/h and the profit chart
- Every drop of the session with count and value, sorted by rarity
- "Bosses since last …" for every slayer: since the last drop, last Crazy Rare, last RNGesus and last Golden drop (built from your kill and drop history)

## 5.0.152
- Plinko rebuilt: bigger board with 12 peg rows and 13 slots. The ball now glides smoothly on real bounce arcs, with a glowing trail, squash on every hit, light rings on the pegs and slot dividers. It slows down over the last rows, and when a rare drop sits next to your slot the ball heads right for it until the very last peg
- Wheel rebuilt: golden metal rim with chasing lights, gold dividers with pins, a pointer that gets flicked by the pins and springs back, motion trails at high speed, a shiny hub, and the winning segment lights up while the rest dims
- Wheel fix: segment colors now always match the drop rarity (Crazy Rare no longer looks like RNGesus), plus small rank gems on every segment

## 5.0.151
- The Vitality column is now compact: just "♨ 420" with a short bar, no wider than the Defense value above it

## 5.0.150
- Live Vitality: your current Vitality (e.g. "♨ 420/600") is now tracked live from the action bar, just like mana. It shows as a small crystal bar in its own little column left of the hotbar, under Defense, and updates instantly when you use Vitality (e.g. placing an Overflux)

## 5.0.149
- Fix: in your own inventory (and crafting table / furnace menus), item tooltips now render above the quick-nav tabs and the search button again

## 5.0.148
- Vitality is now always visible: shown under Defense next to the status bars (read from the tab list stats or your SkyBlock profile and remembered)
- Fix: in the Skills and Collections menus, level numbers no longer overlap
- Fix: with "Spin lands on ?" turned on, RNGesus and golden drops (e.g. Shredded Sinew) also stay hidden as "?" on the wheel, Plinko and reel
- The game window now shows the SkyNet logo as its icon and "SkyNet" with the version in the window title

## 5.0.147
- Status bars back to the slim lines right above the XP bar, now in crystal style: purple frame with a soft glow, glossy fill, a shimmer running through and a twinkling crystal sparkle at the fill level
- Absorption continues in gold inside the health line, overflow mana in turquoise inside the mana line
- Bigger labels above the lines (full font size). Defense sits to the left of the hotbar, overflow mana or the Rift time to the right

## 5.0.146
- Status bars in a clean, modern SkyNet look: slim rounded bars in the same style as the other SkyNet panels, sitting exactly where hearts and hunger used to be. Small pixel icons sit next to them (heart, mana quill)
- Numbers in normal size and exactly centered in the bar, easy to read. Very long values automatically drop the commas
- Defense now sits tidily in the row above health (where armor used to be), with a small shield icon. Overflow mana and the Rift time sit on the right
- Held item names no longer overlap the bars
- Fix: the pet display shows the pet head again. Heads are remembered after a restart and load automatically if needed

## 5.0.145
- Status bars look much fancier: glossy glass capsules with a metallic purple frame, glow, shine, a light edge at the fill level, a diagonal shimmer and a little sparkle
- New icons in round crystal sockets: a pixel heart (red, gold with absorption, green in the Rift) and a colorful mana quill
- Numbers are bigger and always exactly centered in the bars, with a dark outline for readability. The scale lines are gone

## 5.0.144
- Status bars redesigned: thick crystal capsules with a glowing purple frame, gradient fill, shine and a soft shimmer. Health is red up to your max, absorption continues in gold. Mana is blue, overflow continues in turquoise
- Big, readable numbers right inside the bars (with thousands separators). Defense and Rift time sit in small crystal pills above
- Fix: the hunger bar and armor points are now really gone in SkyBlock

## 5.0.143
- Crystal Hollows gamble: drop ranks now work like Slayer, from the chance per roll and the item's value. Quick Claw and Flawless gemstones are RNGesus (purple), Divan's Alloy and Jade Dye golden. Valuable items like Jaderald rank higher by price
- Crystal Hollows gamble: RNGesus and golden drops always show up as "?" in the reel and in the mystery, like in Slayer

## 5.0.142
- Status bars rebuilt: slim line bars for health (gold with absorption), mana (with overflow line) and, in the Rift, vitality and time left. Values sit small above the bars, defense next to health
- Fix: the bars now always get their values. Before they often never appeared and you saw hearts and hunger instead
- The hunger bar and armor points are gone in SkyBlock (there is no hunger there)
- Ability cooldowns and the Metal Detector read the action bar reliably now

## 5.0.141
- Pet display: smaller pill with the pet's head and its level on it, the name in the pet's rarity color and a thin XP line. Color and head work right after summoning, no need to open /pets first
- Ender Dragon (and every pet except Golden, Jade and Rose Dragon) now shows its level in gold at 100

## 5.0.140
- Slot lock: press L on an inventory slot to lock it. Locked items can't be clicked, moved, swapped with number keys or dropped (Q works neither in menus nor in the world). A small gold lock marks them in menus and on the hotbar. Press L again to unlock
- Pet display: your active pet next to the hotbar with its head, level, rarity color and XP progress. Updates from summon, Autopet and level-up messages and from the Pets menu

## 5.0.139
- Storage preview: hover a backpack or an Ender Chest page in /storage and see its contents in a crystal grid (rarity glow included). Contents are remembered from the last time you opened it
- Personal Compactor / Deletor: the tooltip lists every item it is set to, and whether the Deletor is on
- Status bars also work when the action bar comes without color codes
- Compact damage numbers now also catch color-coded damage tags
- Ability cooldowns no longer start when the ability failed because of missing mana
- Crystal Hollows: waypoint messages are clearer ("Waypoint found", "Waypoint refined")
- /skynet <section> works as before, without console warnings

## 5.0.138
- Item tooltips now always sit on top of the quick navigation tabs, the search field and the container value
- Crystal Hollows gamble: the Crystal Nucleus loot, RNG meter and rare drop messages stay hidden until the reel has landed. No more spoilers in chat; they show up right after
- Crystal Hollows gamble: new reel in the same style as Slayer and Dungeons, with wheel and plinko modes, mystery "?" baits and teases. Divan's Alloy and Jade Dye are golden, Flawless gemstones glow purple

## 5.0.137
- Wiki lookup (F4) now opens the Fandom wiki
- Tooltips: dungeon items show their quality and the floor they dropped from
- Tooltips: stacking enchants (Expertise, Compact, Cultivating, Champion, Hecatomb, Absorb, Toxophilite) show progress to the next level
- Tooltips: the date an item was obtained
- Drills: fuel bar under the item in your hotbar and in menus
- Compact damage: big damage numbers become short (12.3M); crits glow in a crystal gradient
- Item heads in menus load faster from SkyNet's own data

## 5.0.136
- Quick navigation: crystal tabs above and below every SkyBlock menu and your inventory. One click opens Skills, Collections, Pets, Wardrobe, Sacks, Accessory Bag, Storage, Auction House, Bazaar or Crafting, or warps you to your Island, the Hub, the Garden or the Dungeon Hub. The tab of the open menu glows gold
- Rarity glow: every item gets a crystal background in its rarity color (opacity adjustable)
- Slot numbers: pet level, enchanted book tier, skill and collection levels, minion tier, HOTM/HOTF perk levels
- Inventory search: Ctrl+F or the magnifier next to any menu. Matches glow gold, everything else dims, the match count sits in the field. It stays on while you flip through storage pages
- Container value: total value of chests, backpacks, Ender Chest pages, the vault and minions; hover it for the most valuable items
- Wiki lookup: press F4 on an item to open its wiki page
- Status bars: crystal bars for health (absorption in gold), mana (with overflow) and defense replace hearts and hunger. The action bar keeps only the rest (skill XP, abilities, Rift time)
- Ability cooldowns are shown on the item, in menus and in the hotbar
- Dwarven Mines: Fetchur's item in chat, Puzzler solver marks the right block, finished commissions glow green
- Quiver warning at 50, 10 and 0 arrows
- Player menu: the SkyNet button under "Selected Emblem" now says "Open Profile" and moves so it never covers menu items
- All new options: Right Shift → Inventory & QoL

## 5.0.135
- Crystal Hollows: Metal Detector solver (Mines of Divan, Jade Crystal parts) rebuilt. It no longer needs a block-exact Mines center: a center that is 1–4 blocks off (Keeper hologram height) is corrected automatically and learned after the first find per lobby. Before, it found no spot and restarted endlessly
- Metal Detector: fallback without Keepers now searches in 3D instead of only at your own height; possible spots in one column count as one marker ("dig down here")
- Fix: crash "Components not bound yet" when menus drew item icons during a server switch or before joining a world (Slayer menu, item textures, fishing icons)

## 5.0.134
- Simple loading screen when joining Hypixel (logo, SKYNET, progress bar; no island scene)
- New main menu in a mystic SkyBlock look with animated SKYNET lettering; Hypixel is added to the server list automatically (never joined by itself); styled multiplayer and singleplayer screens
- New side menu in /skynet (grouped, colored icons) with the animated logo and lettering
- SkyNet View: /skynet view <name> opens a player's profile with 3D skin; button under "Selected Emblem" in the player menu
- Faster profile loading (parallel lookup, cached names, cached profile data, more threads)
- Fix: Player Compare names overlapping
- Fix: crash when opening Stats and other module menus before joining a world

## 5.0.133
- New logo: SN monogram with a block island scene (clock tower hall, void fountain, market, mountain). Animated Discord server icon, new mod icon and bot avatar. Removed the 'Legendary' wording from the bot texts

## 5.0.132
- Logo redone as hand-made pixel art (island, crystal, coin, sunset sky, gold wordmark). Same new look for the Discord server icon (animated) and 35 custom SkyBlock-style emojis (docs/emoji)

## 5.0.131
- New logo: redone mod icon (block island with tree, ore and coin, gold frame, SkyNet wordmark) for the mod menu and Discord

## 5.0.130
- Hypixel rules: SkyNet no longer sends any command on its own when joining. Auto-join to SkyBlock (auto-connect + `/skyblock`) is removed; the loading animation now only plays when you join Hypixel yourself (setting: "Loading animation when joining Hypixel")
- Party detection without the hidden `/pl`: reads party messages, the tab list ("Party (n)") and remembers your party over a rejoin or game restart (up to 6 min, like Hypixel's offline kick). Player chat can no longer fake party state
- If you type `/pl` yourself it is read as before

## 5.0.129
- Fishing gamble: the stars now show how rare the drop is for that sea creature. All 3 light up only for its rarest drop (or most valuable, per setting), the second rarest gets 2, other known drops 1.

## 5.0.128
- Music: removed the dark sidebar panel, its divider line and the extra gradient edge, so the menu background matches every other module menu.

## 5.0.127
- Titanoboa: the drop finale (title with the item name, totem, fireworks) never played because its sound cue number collided with the Titanoboa hit sounds. It now has its own cue.
- Music now uses the same SkyNet header as every other module menu (logo, big title, tagline, now playing, module tabs); the player sits below it.
## 5.0.126
- Stats sorted by module: each module shows the Hypixel profile values first, then SkyNet's own trackers (Slayer, Dungeons, Mining, Farming, Fishing, Diana), then Crimson Isle, Rift, Auctions, Essence, Money.
- Jacob's medals moved to a new "Jacob's Contests" card (contests joined, best brackets, medals in inventory, perks).
- New profile stats: combat & bestiary, S+ best times per floor, Glacite (mineshafts, fossils, corpses), fishing (items fished, treasures, sea creature kills, trophy fish), mythological ritual, Kuudra runs per tier, Dojo points, Rift (motes, Enigma Souls), auctions, gifts.
- Module tab bar is now one shared component: Music uses the same full-size tabs as every other menu.
## 5.0.125
- New **Experiments** menu in the module look: SkyNet now records every Superpairs run (tier, revealed rewards, pairs found) and shows each reward with your own rate - found in x% of runs, seen in y% - filterable by tier; plus run overview, last run and the solver switches. Rates come only from your own runs
- Stats: search box (matches section titles, stat names and values) and your Hypixel profile stats - SkyBlock level, Fairy Souls, purse/bank, Magical Power, skills, Catacombs level, secrets and secrets/run, class levels, floor and master completions, slayer levels and boss kills, HOTM and powder, Jacob's medals, Crimson Isle reputation, essence
- Module bar now also in the Music menu, so you can switch from Music to any other module

## 5.0.124
- Fishing drops: the reveal finale (title with the item name and creature/tier, totem sound and particles, fireworks) was skipped for every creature with a full-screen 3D scene since 5.0.115 - it now plays for all fishing drops again

## 5.0.123
- Stats now open in their own menu in the module look (same header, module bar, cards and footer as the Slayer menu): one card per tracker in the module's colour, 2-3 columns, scrollable, live values. Opens from the module bar, the main menu (O) tab or `/skynet stats`
- Module bar now lists every module: added Experiments (opens its settings), Music and Stats

## 5.0.122
- New **Stats** tab in the main menu (O, or `/skynet stats`): every saved tracker in one place - Slayer (bosses, avg kill time, earned/spent/profit per slayer), Zealots, Dungeon RNG drops per floor, Diana, Crystal Hollows runs, Fishing, Mining corpses, Farming pests and Money methods (coins/h)
- Great White Shark jackpot reworked: the shark is hooked - it breaches straight out of the water at the bobber with a taut line and bent rod, thrashes in the air and is then reeled in head-first into your face

## 5.0.121
- Great White Shark pond: water now looks like vanilla Minecraft water - default biome tint, one shared animation frame, even opacity over an opaque deep base (no more tile grid or seams)
- Pond shore rebuilt from real blocks: sand and grass at one height, visible sand/dirt block sides along the pond edge instead of the stepped, dark-edged sand ring

## 5.0.120
- Great White Shark pond: water rebuilt - tiles no longer overlap (no more bright grid lines), each tile runs its own animation frame (no visible tile pattern), depth-based colour and opacity with a sky-reflection tint towards the back, uniform sand/mud bed instead of a gravel checkerboard
- Pond: lily pads keep a minimum distance (no more stacked pads), always render above the water, vary in size and sway gently; sun glints sparkle on the water and ripple rings appear now and then; splash/ripple rings always render above the water

## 5.0.119
- Great White Shark: new scene at a small Fishing Festival pond (dock, sand bank, lily pads, reeds, oaks, festival flags). You fish from the dock; a shark fin circles your bobber and lunges at it three times. A bite yanks the bobber under; if it does not bite, the fin turns away and dives and the drop is lost. Three bites: the shark bursts out of the pond and jumps right into your face ("CHOMP!") with its own sounds
- The finale text is no longer "JACKPOT" for every creature: shark = "CHOMP!", the others show their name

## 5.0.118
- 3D models: mirrored faces (most sides of the vanilla models, e.g. the Elder Guardian) were culled by the GUI renderer and showed up empty or see-through; they are now flipped back before drawing, so every side is textured

## 5.0.117
- Fishing scenes: no more shooting at the sea creatures. Each one now tries its own action three times (Thunder calls lightning, Jawbus slams, Plhlegblast erupts geysers, Yeti throws chunks, Reaper swings, Phantom casts, Emperor fires arrows, Hydra slashes, Gator death rolls, etc.). A success gives a golden burst, a failure fizzles in smoke and the creature leaves. All three = golden jackpot light instead of a kill
- Wiki Tiki: the three lower Tiki heads stand backwards and turn around to face you one by one like slot reels (fail = a head gets stuck sideways); heads no longer show their blank sides; torches next to the totem
- Cleaner water: larger tiles, less transparency, less seabed clutter
- HUD shows the creature's task and three attempt icons instead of health bar and damage numbers

## 5.0.116
- Fishing: every rare sea creature now has its own full-screen 3D scene like the Titanoboa (`fishing/MobScene`), with Hypixel-accurate looks instead of generic skins: Thunder = Elder Guardian, Lord Jawbus = Iron Golem (cracks after hits), Plhlegblast = giant Squid, Reindrake = Ender Dragon, Loch Emperor = Guardian ridden by a skeleton with the Emperor skull, red leather armor and bow, Water Hydra = Zombie with the Hydra skull, blue leather armor and diamond sword (second Hydra at 50 %), Ragnarok = skeleton horse with rider; Reaper, Phantom Fisher, Yeti, Great White Shark and Alligator use their original Hypixel NPC skins, Fiery Scuttler and Blue Ringed Octopus are their head on an invisible armor stand
- Each scene has its location (Crimson Isle lava, Spooky Festival night, Jerry's Workshop, ocean/hotspot, Moonglade Marsh, Hub, Backwater Bayou) and the creature's own attacks (lightning and eye laser, fireballs and fire sphere, lava geysers, fire waves, scythe sweeps, rod casts, thrown ice blocks, fire breath, ink clouds, arrows, death rolls)
- Three attempts per scene: hits turn the creature red with knockback, Hypixel-style crit damage numbers and a nameplate health bar; the last attempt is slower with a heartbeat. A miss shows "MISS!" and the creature dodges and dives, vanishes or flies away; three hits = Minecraft death animation and the main drop
- Exact vanilla entity models (`common/mesh/McModel`, exported geometry in `assets/skynet/mcmodels`) with poses, attachments (held items, skull helmets) and armor layers
- Titanoboa: the boa swims away in a straight line, so every part is visible and shot one after another from the tail to the head (no more shooting through parts); the last three shots get slower; without the jackpot a shot misses ("MISS!"), the boa dodges and dives and there is no Titanoboa Shed
- Wiki Tiki: correct Tiki Mask head texture on all four stacked heads (was the Cheeky/Shrieky/Sneaky Tiki heads)
- Bestiary in the fishing menu shows the new accurate models

## 5.0.115
- New 3D engine (`common/mesh`: Mesh, Raster, Figure, MeshGui): skinned full-body models from 64×64 player skins (legacy 64×32 mirroring), box-UV cubes, painter's sort with perspective subdivision; world rendering via `Pop3D.addMesh` (custom geometry, cutout/translucent), with ground clipping so creatures rise out of the floor
- Fishing drop animations: all rare sea creatures are now animated 3D models with their Hypixel skins instead of spinning heads (`fishing/CreatureFx`); props (scythe, trident, rod) held in the hand; old head animations stay as fallback if mesh rendering fails
- Wiki Tiki: 3D totem pole with spinning Tiki heads, gold bands, feather crown and torches
- Titanoboa: rebuilt as a full-screen 3D scene (`fishing/BoaScene`): bayou river with animated water, mangroves, lily pads, fog, fireflies; the boa rises out of the river with sea-serpent humps, opens its jaw, tongue flicks; scope shots blow the body apart into debris
- New: 3D bestiary in the fishing menu (hover a creature in the catalog → it spins as a 3D model with caught / since / share and a test button)


## 5.0.114
- Titanoboa: Minecraft-style body - a chain of axis-aligned blocks textured with the Hypixel Titanoboa head skin (scale back face plus top face), shrinking towards the tail, parts alternately shaded so they can be counted; the head is axis-aligned too and got a top face

## 5.0.113
- Fishing gambling: the header during the animation only shows the sea creature, no longer the drop tier (it gave the result away, e.g. "CRAZY RARE DROP")
- Titanoboa: reworked colours - muted olive body matching the Hypixel head, belly drawn as one continuous band (no more yellow crescents), subtler spots and shine; warmer sky light, calmer floor without moss patches, slightly darker foliage/grass, smaller cocoa pods

## 5.0.112
- Titanoboa: head now uses the Hypixel Titanoboa head texture again, shown at an angle (side face with the eye + narrower shaded front with nostrils, plus the hat layer with brows and fangs); body colours taken from that texture
- Titanoboa: foreground ferns are smaller and only at the bottom edge, so they no longer cover the boa or the crosshair

## 5.0.111
- Titanoboa: jungle rebuilt from real Minecraft textures - jungle log trunks with buttress roots, moss and cocoa pods, hanging vines, layered jungle/azalea leaf canopy, hazy distant trees and hills, light rays, floating spores, moss/grass floor with depth shading, grass, ferns, flowers and mossy rocks in front of and behind the boa, big foreground ferns
- Titanoboa: new profile head with a yellow slit-pupil eye, nostril, mouth and light lower jaw; body with light belly, dark saddle spots and shine

## 5.0.110
- Titanoboa: the camera now follows the boa as it slithers through a scrolling jungle (parallax: distant trees, trunks with bark and vines, light rays, grassy floor, ferns in front); the body follows the head's path exactly
- Titanoboa: parts are shot one after another with more time in between (450 ms instead of 240 ms, scope from 1.2 s, first shot at 2 s); the crosshair tracks each target and turns red just before firing; debris stays in the world and scrolls away

## 5.0.109
- Titanoboa: completely new full-screen 2D animation instead of the 3D one - a swamp jungle scene, the boa slithers in as one continuous tapering body (7 alternately shaded parts, countable) with the Titanoboa face as head and a flicking tongue; a crosshair appears, moves from the tail towards the head and shoots part by part (debris, flash, screen shake), counter "x/7 parts" / HEADSHOT at the top

## 5.0.108
- Titanoboa: the route is planned once per animation from the blocks around you (flat ground with free space above, no walls, ceilings or leaves; picks among several arcs in front of you), pieces rest on the real collision height and never sink into step edges
- Titanoboa: shorter body (14 pieces while slithering, 2 pieces per hit segment in the scope)

## 5.0.107
- Titanoboa: body pieces use a new uniform scale texture and block-shaped segment (no more head-looking segments)
- Titanoboa digging phase: a continuous tapering body that follows the head and rests on the actual blocks (no more jumping through the air)

## 5.0.106
- Item icons (spin wheel and everywhere ItemTex draws): 3D item models such as heads are now measured (model bounds in GUI view) and scaled so every item fills its box equally
- Titanoboa sniper scope: the boa is now one continuous, tapering body (3 overlapping scale pieces per hit segment) that slithers in an S-wave diagonally across the scope

## 5.0.105
- Spin wheel (and all spin views): item icons now all appear the same size - transparent borders of web/local icon images are trimmed and every icon gets the same margin; the mystery "?" matches the item size
- Titanoboa sniper scope: the snake now lies diagonally across the scope (head top left, tail bottom right) so you can count how many segments get shot

## 5.0.104
- Slayer gambling (mystery spin on): on every spin the RNGesus/golden drops in the reel show as "?" (bait); if you actually hit an RNGesus/golden drop, the spin lands on the "?" and the item is revealed afterwards

## 5.0.103
- Slayer gambling (mystery spin on): "?" is only bait - on every spin the RNGesus/golden drops in the reel show as "?", the win is always the real item

## 5.0.102
- Dungeon gambling: the "Rolling..." cover is fully opaque, the item no longer shows through

## 5.0.101
- Dungeon gambling: the reward chest is only covered when it actually rolls (valuable item or Bedrock S+); chests without anything valuable open normally
- Dungeons: blood path, blood door and blood marker stay visible after the blood room is opened by someone else and only disappear once you enter the blood room yourself

## 5.0.100
- Dungeon gambling: the reward chest is only covered the first time it is opened (when it rolls); reopening it no longer shows the black screen
- Creeper Beams solver: the connections are fixed once you enter the room and no longer change

## 5.0.99
- Dungeon gambling: the reward chest is covered ("Rolling...") until the roll has started, so its contents are no longer visible before the spin

## 5.0.98
- Fishing: no slot reel anymore; the scene itself is the gamble and only the creature's main drop completes it (all 3 tiki masks turned, whole Titanoboa body shot off, 3 of 3 trials for the others)
- Setting: jackpot = rarest or most valuable drop
- Titanoboa: one head and 7 body segments with a uniform scale texture

## 5.0.97
- Chat is hidden during every gambling animation (spin/reveal screens, HUD mini spin, fishing gamble)

## 5.0.96
- Fishing gamble: the animation plays first and its outcome matches the drop (Wiki Tiki: how many masks turn around; Titanoboa: how many segments get shot off, headshot = jackpot; other creatures: three luck stars)
- Small slot reel with original textures after the animation instead of the full slot screen
- Tiki Mask texture stays correct while spinning; Titanoboa body is one uniform texture

## 5.0.95
- Sven T5 solver: the chief the boss went into stays marked green until it dies

## 5.0.94
- Fishing gambling: spin over the creature's drops before the 3D reveal
- Catches-since counts every catch for every creature; tracker shows all areas you fish at once
- Download now via GitHub Releases

## 5.0.93
- All item textures now come straight from the Hypixel SkyBlock Resource Pack, bundled in the jar (1560 items), so they are always correct, even off Hypixel
- Head-type drops (Warden Heart, Sinful Dice, Tiki Mask and more) use their original skins
- Applies everywhere: fishing animations, slayer and dungeon spins, reveals

## 5.0.92
- Fishing: every rare sea creature has its own animation (new: Ragnarok, Alligator, Plhlegblast, Fiery Scuttler, Phantom Fisher, Blue Ringed Octopus, Water Hydra, Reindrake)
- Fishing: better terrain detection – follows steps up and down, ignores leaves and cave ceilings; the shark fin prefers water within 4 blocks and leaps out of the blocks at steps
- Original Hypixel head textures bundled for sea creatures, Tiki totems and head-type drops (always shown, no repo needed)
- Wiki Tiki tower: big, close-up and spinning like the original
- Join animation: the pickaxe is a real 3D item held in the hand with a wrist swing, water flows cleanly without seams
- Slayer reveal: the target inventory slot no longer shows the item before it lands
- RNG meter: Experimentation Table, Dungeons and other RNG meters no longer overwrite slayer progress

## 5.0.91
- Fishing drop animations with original textures: sea creature heads, the three original Tiki totems stacked as a tower
- Scenes use the blocks around you: Titanoboa and shark burrow through the ground, the shark leaps at you, Jawbus breaks out of the ground, lightning hits the real ground, frost spreads over the ground
- The drop item now faces you
- "?" in the slayer/dungeon spin only for PRAY TO RNGESUS and GOLDEN DROP

## 5.0.90
- Fixed missing models (purple/black)
- Original textures from Hypixel's server resource pack and the NEU item repo

## 5.0.89
- Join animation fully in 3D
- Totem-style fishing drop animations with world effects
- "?" in the spin is only bait, you always win the real item

## 5.0.88
- Unified menus for all modules, module tabs without cursor jumps
- Fishing gamble with its own scene per high sea creature

## 5.0.85 – 5.0.87
- Skill menus for Mining, Farming and Fishing
- Drop overview per skill, reworked farming pests

## 5.0.83 – 5.0.84
- SkyNet Settings, Mining, Farming, Fishing and Experiments
- Join animation

## 5.0.79 – 5.0.82
- New submod: SkyNet Money (methods, HUD, alerts)
- Party survives a rejoin
- Fixed 3D heads in the reveal

## 5.0.73 – 5.0.78
- Voidgloom solver, Special Zealot tracker
- Spin threshold per slayer, settings with icons

## 5.0.66 – 5.0.72
- Sven T5 solver
- Exact quest cost from the purse, standard drops from sacks

## 5.0.55 – 5.0.65
- Reworked profit, session chart
- New slayer reveal with a real 3D item, spoiler protection

## 5.0.45 – 5.0.54
- Party roll as a mini window, fragments, MF forge
- Dungeon gambling, floor cinematic, drop list, boss HP bar
