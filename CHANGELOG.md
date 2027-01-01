# Changelog

## [3.235.0](https://github.com/yschimke/compose-preview-server/compare/v3.234.0...v3.235.0) (2027-01-01)


### Bug Fixes

* **deps:** update compose-ai-tools to 2.116.1, the daemon to 3.31.0 and contracts to 3.52.1 ([#2322](https://github.com/yschimke/compose-preview-server/issues/2322)) ([afcc2d0](https://github.com/yschimke/compose-preview-server/commit/afcc2d0dd0b17ebed4416285de10c3417bc528d9))
* **deps:** update compose-ui-builder to 3.184.0 ([#2324](https://github.com/yschimke/compose-preview-server/issues/2324)) ([d11b4dc](https://github.com/yschimke/compose-preview-server/commit/d11b4dc420673d2b6a33cd0ff6c32fbb80c20c57))

## [3.234.0](https://github.com/yschimke/compose-preview-server/compare/v3.233.0...v3.234.0) (2026-12-26)


### Bug Fixes

* **deps:** move to compose-ai-tools 2.115.5 so Element X renders ([#2316](https://github.com/yschimke/compose-preview-server/issues/2316)) ([9277786](https://github.com/yschimke/compose-preview-server/commit/92777863c22de2e50924ca775a776ef2fad324ca))

## [3.233.0](https://github.com/yschimke/compose-preview-server/compare/v3.232.0...v3.233.0) (2026-12-26)


### Features

* **server:** animate terminal renders, sending only changed cells ([#2310](https://github.com/yschimke/compose-preview-server/issues/2310)) ([af835df](https://github.com/yschimke/compose-preview-server/commit/af835df709824113db4cb0328ac379322d5c7b43))
* **server:** draw renders in a terminal with curl ([#2308](https://github.com/yschimke/compose-preview-server/issues/2308)) ([5c4e714](https://github.com/yschimke/compose-preview-server/commit/5c4e714dcd866fb5278b382c37df9dbe8ffe2c4d))


### Bug Fixes

* **deps:** move to compose-ai-tools 2.115.4 so guest catalogs render ([#2314](https://github.com/yschimke/compose-preview-server/issues/2314)) ([65d7446](https://github.com/yschimke/compose-preview-server/commit/65d74462862f557eecf15a4fe31c057408fed6b2))
* stop lending spare sandbox workers to render-guest daemons ([#2315](https://github.com/yschimke/compose-preview-server/issues/2315)) ([3b66702](https://github.com/yschimke/compose-preview-server/commit/3b667026cd6c9155fe433734140485b5d49a70ea))


### Reverts

* remove the terminal view of renders ([#2308](https://github.com/yschimke/compose-preview-server/issues/2308), [#2310](https://github.com/yschimke/compose-preview-server/issues/2310)) ([#2311](https://github.com/yschimke/compose-preview-server/issues/2311)) ([6ce2ede](https://github.com/yschimke/compose-preview-server/commit/6ce2ede912255c636d3ba04e39d59f73ba0fa93a))

## [3.232.0](https://github.com/yschimke/compose-preview-server/compare/v3.231.0...v3.232.0) (2026-12-21)


### Features

* **agent-grants:** keep access requests open for six hours ([#2302](https://github.com/yschimke/compose-preview-server/issues/2302)) ([d67f8c7](https://github.com/yschimke/compose-preview-server/commit/d67f8c74cb211b7ac8925f82fec76aea8d5ea5d4))
* bump composeai-ui-builder to 3.183.0 ([#2305](https://github.com/yschimke/compose-preview-server/issues/2305)) ([6e2f7ce](https://github.com/yschimke/compose-preview-server/commit/6e2f7cebbd0bfbd8bde29edfa4ac767dc75518b3))

## [3.231.0](https://github.com/yschimke/compose-preview-server/compare/v3.230.0...v3.231.0) (2026-12-21)


### Features

* bump composeai-ui-builder to 3.182.0 and drop editor OpenRouter CSP ([#2298](https://github.com/yschimke/compose-preview-server/issues/2298)) ([c4964aa](https://github.com/yschimke/compose-preview-server/commit/c4964aaec7a8932192dd6ac7dee711f0f2dd03b8))


### Bug Fixes

* compile UI Builder designs with uploaded JPEG photos ([#2301](https://github.com/yschimke/compose-preview-server/issues/2301)) ([74c5351](https://github.com/yschimke/compose-preview-server/commit/74c53517ba0660587b4dca9035ce9cd3c18c73ed))

## [3.230.0](https://github.com/yschimke/compose-preview-server/compare/v3.229.0...v3.230.0) (2026-12-20)


### Features

* add ui_builder_copy_design_into ([#2295](https://github.com/yschimke/compose-preview-server/issues/2295)) ([bb72942](https://github.com/yschimke/compose-preview-server/commit/bb72942018cd36111c10ec1f49039ea44d01e22e))


### Bug Fixes

* draw ha-cards pictures in ui_builder_view PNGs ([#2296](https://github.com/yschimke/compose-preview-server/issues/2296)) ([866405b](https://github.com/yschimke/compose-preview-server/commit/866405bed6411496d9ab0d807725956253d89513))

## [3.229.0](https://github.com/yschimke/compose-preview-server/compare/v3.228.0...v3.229.0) (2026-12-20)


### Features

* let a link ask a design's owner to share it with the operator ([#2294](https://github.com/yschimke/compose-preview-server/issues/2294)) ([30e6cdd](https://github.com/yschimke/compose-preview-server/commit/30e6cdda764349e2afc1f8a6540c90d967da6dc0))


### Bug Fixes

* **deps:** update dependency ee.schimke.composeai:rc-players-bom to v4.18.1 ([#2293](https://github.com/yschimke/compose-preview-server/issues/2293)) ([c3824ab](https://github.com/yschimke/compose-preview-server/commit/c3824aba73a24635ea73219a936dd5be5f411343))
* **security:** enforce CSRF checks, symlink containment, and workflow credential isolation ([#2291](https://github.com/yschimke/compose-preview-server/issues/2291)) ([b45ad68](https://github.com/yschimke/compose-preview-server/commit/b45ad68a239af4a8e81bb8fc11d461569c2495cb))

## [3.228.0](https://github.com/yschimke/compose-preview-server/compare/v3.227.0...v3.228.0) (2026-12-19)


### Features

* **mcp:** name UI Builder capabilities and the skills in initialize ([#2285](https://github.com/yschimke/compose-preview-server/issues/2285)) ([f88d90b](https://github.com/yschimke/compose-preview-server/commit/f88d90be044cbe2497b02c22909cd17ede38c0e1))


### Bug Fixes

* **deps:** update dependency ee.schimke.composeai:compose-ai-tools-bom to v2.113.4 ([#2287](https://github.com/yschimke/compose-preview-server/issues/2287)) ([3c94d8a](https://github.com/yschimke/compose-preview-server/commit/3c94d8a39be1055ead21fa9aee06ffa1355862e2))
* **deps:** update dependency ee.schimke.composeai:compose-preview-daemon-bom to v3.30.8 ([#2288](https://github.com/yschimke/compose-preview-server/issues/2288)) ([5cd5f7a](https://github.com/yschimke/compose-preview-server/commit/5cd5f7a44f8083488cab69389191422064d620b4))
* **deps:** update dependency ee.schimke.composeai:rc-players-bom to v4.17.0 ([#2289](https://github.com/yschimke/compose-preview-server/issues/2289)) ([a3a8f64](https://github.com/yschimke/compose-preview-server/commit/a3a8f64ef1999009d397c734c0df0f74f8c0cf9e))
* **ui-builder:** answer builder MCP tools from the process that holds the designs ([#2284](https://github.com/yschimke/compose-preview-server/issues/2284)) ([8e222f4](https://github.com/yschimke/compose-preview-server/commit/8e222f40a5e6cc49287ed10b2d4d0fa2cd512bd1))

## [3.227.0](https://github.com/yschimke/compose-preview-server/compare/v3.226.0...v3.227.0) (2026-12-19)


### Features

* pack a watch face's font assets as res/font ([#2283](https://github.com/yschimke/compose-preview-server/issues/2283)) ([f56f5f7](https://github.com/yschimke/compose-preview-server/commit/f56f5f75eb216af8c178b4ff88d579576f71b1af))


### Bug Fixes

* **deps:** update dependency ee.schimke.composeai:compose-ai-tools-bom to v2.113.2 ([#2277](https://github.com/yschimke/compose-preview-server/issues/2277)) ([840675a](https://github.com/yschimke/compose-preview-server/commit/840675aa1d672e52f4fc70cfa3503a251f7f22b2))
* **deps:** update dependency ee.schimke.composeai:compose-preview-contracts-bom to v3.52.0 ([#2278](https://github.com/yschimke/compose-preview-server/issues/2278)) ([4f627bb](https://github.com/yschimke/compose-preview-server/commit/4f627bb752e143b231e4904cf3df8be17cee7ad1))
* **deps:** update dependency ee.schimke.composeai:rc-players-bom to v4.16.0 ([#2279](https://github.com/yschimke/compose-preview-server/issues/2279)) ([f55dc4a](https://github.com/yschimke/compose-preview-server/commit/f55dc4a54753cc9b46254879299a7283c256c171))
* **ui-builder:** write each search bar for the record before generating it ([#2282](https://github.com/yschimke/compose-preview-server/issues/2282)) ([9f9a46c](https://github.com/yschimke/compose-preview-server/commit/9f9a46c544b9d5ab84532e1e1acdc0ee1f88ed7b))

## [3.226.0](https://github.com/yschimke/compose-preview-server/compare/v3.225.0...v3.226.0) (2026-12-19)


### Bug Fixes

* **deps:** bump compose-ui-builder to 3.177.0 ([#2280](https://github.com/yschimke/compose-preview-server/issues/2280)) ([a52ac45](https://github.com/yschimke/compose-preview-server/commit/a52ac4545b95e512e152b356215eb266ff473e57))
* **deps:** update dependency ee.schimke.composeai:compose-preview-daemon-bom to v3.30.6 ([#2274](https://github.com/yschimke/compose-preview-server/issues/2274)) ([0786b60](https://github.com/yschimke/compose-preview-server/commit/0786b6073aa0c9c5bd6c50416e9112edeee6382b))
* **deps:** update dependency ee.schimke.composeai:livery-bom to v0.33.0 ([#2251](https://github.com/yschimke/compose-preview-server/issues/2251)) ([3989acc](https://github.com/yschimke/compose-preview-server/commit/3989acc8cd5d9a0d8e2e04e27b034f39b3b23995))
* **deps:** update rc-players ([#2252](https://github.com/yschimke/compose-preview-server/issues/2252)) ([d0b10cd](https://github.com/yschimke/compose-preview-server/commit/d0b10cd67b2682bc783e3db8caba676d2625bd3b))
* **serve:** disambiguate sidecar jars by group when module names collide ([#2276](https://github.com/yschimke/compose-preview-server/issues/2276)) ([be31485](https://github.com/yschimke/compose-preview-server/commit/be3148514c897affc17812796e2a6af4fb79e0bf))

## [3.225.0](https://github.com/yschimke/compose-preview-server/compare/v3.224.0...v3.225.0) (2026-12-18)


### Bug Fixes

* **deps:** bump compose-ui-builder to 3.176.0 ([#2272](https://github.com/yschimke/compose-preview-server/issues/2272)) ([edc5a52](https://github.com/yschimke/compose-preview-server/commit/edc5a525d72e7410d9023684a79f3c40cb3f4f06))

## [3.224.0](https://github.com/yschimke/compose-preview-server/compare/v3.223.0...v3.224.0) (2026-12-18)


### Features

* **designs:** add collapsible folders, bulk folder moves, and folder-level permissions ([#2268](https://github.com/yschimke/compose-preview-server/issues/2268)) ([bd98ada](https://github.com/yschimke/compose-preview-server/commit/bd98adab84aa438457eb28537f42dc7938fc52b6))
* **ui-builder:** daily design backups, listed and restorable by the broken-design tools ([#2270](https://github.com/yschimke/compose-preview-server/issues/2270)) ([faee115](https://github.com/yschimke/compose-preview-server/commit/faee1156028a9e7cff0f15dc91792919cca5e994))


### Bug Fixes

* **deps:** update ktor to v3.6.3 ([#2263](https://github.com/yschimke/compose-preview-server/issues/2263)) ([7bae185](https://github.com/yschimke/compose-preview-server/commit/7bae18511cd5e4eef4ea537288f208c88cf7960a))

## [3.223.0](https://github.com/yschimke/compose-preview-server/compare/v3.222.0...v3.223.0) (2026-12-17)


### Features

* **ui-builder:** repair a broken design's catalog pin without resending it ([#2259](https://github.com/yschimke/compose-preview-server/issues/2259)) ([f20b80d](https://github.com/yschimke/compose-preview-server/commit/f20b80d775bbbcffdcb8dc5292e61139e4976593))

## [3.222.0](https://github.com/yschimke/compose-preview-server/compare/v3.221.0...v3.222.0) (2026-12-17)


### Bug Fixes

* **deps:** update compose-preview-ui-builder-bom to 3.172.0 ([#2258](https://github.com/yschimke/compose-preview-server/issues/2258)) ([66de4e9](https://github.com/yschimke/compose-preview-server/commit/66de4e9d08f4835e650c29c1f518ecb95ecc90ff))

## [3.221.0](https://github.com/yschimke/compose-preview-server/compare/v3.220.0...v3.221.0) (2026-12-17)


### Features

* **ui-builder:** broken-design tools behind ui-builder-admin-repair ([#2257](https://github.com/yschimke/compose-preview-server/issues/2257)) ([1d13d43](https://github.com/yschimke/compose-preview-server/commit/1d13d43beb581fdd22b136b79d912efba97fc02d))


### Bug Fixes

* **deps:** update androidx-compose to v1.0.0-alpha26 ([#2255](https://github.com/yschimke/compose-preview-server/issues/2255)) ([b8c1bb5](https://github.com/yschimke/compose-preview-server/commit/b8c1bb537202c21124f9c1576e8dfff31b308af6))

## [3.220.0](https://github.com/yschimke/compose-preview-server/compare/v3.219.0...v3.220.0) (2026-12-16)


### Bug Fixes

* **image:** offer the ui-builder-repair agent-grant capability by default ([#2253](https://github.com/yschimke/compose-preview-server/issues/2253)) ([03b2301](https://github.com/yschimke/compose-preview-server/commit/03b230160f41c6d5b997681e200d959514aefc45))

## [3.219.0](https://github.com/yschimke/compose-preview-server/compare/v3.218.0...v3.219.0) (2026-12-16)


### Features

* **ui-builder:** ui_builder_repair_design, so an agent can repair its approver's unreadable design ([#2243](https://github.com/yschimke/compose-preview-server/issues/2243)) ([41130f0](https://github.com/yschimke/compose-preview-server/commit/41130f0cdc41b07e2cdc430791a3c922895ffffc))


### Bug Fixes

* **deps:** update dependency ee.schimke.composeai:compose-ai-tools-bom to v2.112.0 ([#2249](https://github.com/yschimke/compose-preview-server/issues/2249)) ([83164b5](https://github.com/yschimke/compose-preview-server/commit/83164b5ef3c16acea451ae0a1215786a8e49b853))
* **deps:** update dependency ee.schimke.composeai:compose-preview-ui-builder-bom to v3.171.0 ([#2250](https://github.com/yschimke/compose-preview-server/issues/2250)) ([2a15334](https://github.com/yschimke/compose-preview-server/commit/2a15334b827f8c17fd68657d62b5cee9840bac22))

## [3.218.0](https://github.com/yschimke/compose-preview-server/compare/v3.217.0...v3.218.0) (2026-12-16)


### Features

* **serve:** fetch and restore a UI-builder design's stored files over the admin API ([#2242](https://github.com/yschimke/compose-preview-server/issues/2242)) ([37d0611](https://github.com/yschimke/compose-preview-server/commit/37d06117d9ccf0455cc583f2e8a8be04cef2f5b5))


### Bug Fixes

* **harness:** keep the server log when the UI-builder server isn't ready in time ([#2240](https://github.com/yschimke/compose-preview-server/issues/2240)) ([9d83c93](https://github.com/yschimke/compose-preview-server/commit/9d83c93844378d31e5f9e7c9044fa74d56495b08))

## [3.217.0](https://github.com/yschimke/compose-preview-server/compare/v3.216.0...v3.217.0) (2026-12-15)


### Bug Fixes

* **deps:** compose-ui-builder 3.167.0, remote-m3 records come from the served catalog ([#2238](https://github.com/yschimke/compose-preview-server/issues/2238)) ([76b17de](https://github.com/yschimke/compose-preview-server/commit/76b17de0213899f5e6074672f45609f7faf7097b))

## [3.216.0](https://github.com/yschimke/compose-preview-server/compare/v3.215.0...v3.216.0) (2026-12-14)


### Features

* export Remote JSON with the recipes the served catalog declares ([#2236](https://github.com/yschimke/compose-preview-server/issues/2236)) ([0834752](https://github.com/yschimke/compose-preview-server/commit/0834752e845dfd82639fd855d01f8453d64d425d))

## [3.215.0](https://github.com/yschimke/compose-preview-server/compare/v3.214.0...v3.215.0) (2026-12-13)


### Bug Fixes

* **deps:** update compose-ai-tools to 2.110.0 ([#2233](https://github.com/yschimke/compose-preview-server/issues/2233)) ([729fdf7](https://github.com/yschimke/compose-preview-server/commit/729fdf743a3ac46f37ea4f9658f469383d102491))
* **deps:** update compose-ui-builder to 3.165.0 ([#2234](https://github.com/yschimke/compose-preview-server/issues/2234)) ([c229621](https://github.com/yschimke/compose-preview-server/commit/c2296216bb78a1d1f01a4c2f1f9834208d10141f))
* **deps:** update rc-players to v4 ([#2230](https://github.com/yschimke/compose-preview-server/issues/2230)) ([a61ab56](https://github.com/yschimke/compose-preview-server/commit/a61ab560ac097ae7368af5b8229b57ead985ae94))

## [3.214.0](https://github.com/yschimke/compose-preview-server/compare/v3.213.0...v3.214.0) (2026-12-08)


### Bug Fixes

* **deps:** update dependency ee.schimke.composeai:compose-ai-tools-bom to v2.109.2 ([#2217](https://github.com/yschimke/compose-preview-server/issues/2217)) ([64328ff](https://github.com/yschimke/compose-preview-server/commit/64328ff5c88d14cfb281b1c81656b04e06afe9fd))
* **deps:** update dependency ee.schimke.composeai:compose-preview-daemon-bom to v3.30.4 ([#2218](https://github.com/yschimke/compose-preview-server/issues/2218)) ([c2f91ee](https://github.com/yschimke/compose-preview-server/commit/c2f91ee2c332d916e57750bbde6050463f11f02a))
* **deps:** update tools 2.109.2, daemon 3.30.4, ui-builder 3.164.0, rc-players 4.7.0 ([#2219](https://github.com/yschimke/compose-preview-server/issues/2219)) ([5997232](https://github.com/yschimke/compose-preview-server/commit/5997232a8efa7316f960737591402d057acc8c7f))

## [3.213.0](https://github.com/yschimke/compose-preview-server/compare/v3.212.0...v3.213.0) (2026-12-07)


### Bug Fixes

* **deps:** update dependency ee.schimke.composeai:compose-ai-tools-bom to v2.109.1 ([#2213](https://github.com/yschimke/compose-preview-server/issues/2213)) ([8e9c022](https://github.com/yschimke/compose-preview-server/commit/8e9c02209c04f6924ba51f230dc2506d1bc37395))
* **deps:** update dependency ee.schimke.composeai:livery-bom to v0.29.0 ([#2216](https://github.com/yschimke/compose-preview-server/issues/2216)) ([afe7c6e](https://github.com/yschimke/compose-preview-server/commit/afe7c6e4571f077533dc90ef502db9d280f702c1))
* **serve:** bound failure route IDs to avoid ENAMETOOLONG on catalog load ([#2215](https://github.com/yschimke/compose-preview-server/issues/2215)) ([134581d](https://github.com/yschimke/compose-preview-server/commit/134581d1e470449e14e13325eb50fd03f5bad138))

## [3.212.0](https://github.com/yschimke/compose-preview-server/compare/v3.211.0...v3.212.0) (2026-12-04)


### Features

* **server:** add standalone install.sh, stage lib-bta directly, drop serve-wasm fork notes ([#2195](https://github.com/yschimke/compose-preview-server/issues/2195)) ([f97168f](https://github.com/yschimke/compose-preview-server/commit/f97168f5c693519cc2c40812c9e0e523a2b2e4f4))


### Bug Fixes

* confine playground daemon outputs, same-host-only cookie writes, cap pending requests and socket frames ([#2199](https://github.com/yschimke/compose-preview-server/issues/2199)) ([aef564f](https://github.com/yschimke/compose-preview-server/commit/aef564fb0c2a70f9e078646db21ca8ab87a1dbe6))
* **deps:** update androidx-compose to v1.0.0-alpha25 ([#2204](https://github.com/yschimke/compose-preview-server/issues/2204)) ([4a4af88](https://github.com/yschimke/compose-preview-server/commit/4a4af8879c2c096a968509c48276b3f4accc663f))
* **deps:** update dependency ee.schimke.composeai:compose-ai-tools-bom to v2.108.1 ([#2200](https://github.com/yschimke/compose-preview-server/issues/2200)) ([028d514](https://github.com/yschimke/compose-preview-server/commit/028d514f93644afaf0389233f908dab9183fa1e6))
* **deps:** update dependency ee.schimke.composeai:compose-ai-tools-bom to v2.109.0 ([#2205](https://github.com/yschimke/compose-preview-server/issues/2205)) ([94a4a72](https://github.com/yschimke/compose-preview-server/commit/94a4a727b33a060781ad83a2541997ca60409a2f))
* **deps:** update dependency ee.schimke.composeai:compose-preview-daemon-bom to v3.30.2 ([#2209](https://github.com/yschimke/compose-preview-server/issues/2209)) ([252ae0a](https://github.com/yschimke/compose-preview-server/commit/252ae0aa68237ccf8bbc062494da721cffd6d1cc))
* **deps:** update dependency ee.schimke.composeai:compose-preview-ui-builder-bom to v3.162.0 ([#2201](https://github.com/yschimke/compose-preview-server/issues/2201)) ([f5850b1](https://github.com/yschimke/compose-preview-server/commit/f5850b102dc69d815466b7f341aadc2e57fe1c30))
* **deps:** update dependency io.github.classgraph:classgraph to v5.0.3 ([#2212](https://github.com/yschimke/compose-preview-server/issues/2212)) ([305c9f9](https://github.com/yschimke/compose-preview-server/commit/305c9f9cd8e87ea0f009e397a8e707562f565ab5))
* **deps:** update kotlin to v2.5.0 ([#2202](https://github.com/yschimke/compose-preview-server/issues/2202)) ([d3801ef](https://github.com/yschimke/compose-preview-server/commit/d3801ef6f50ed4c55fe032699cb962af371f4e31))
* **deps:** update watchface-tools to v0.13.0 ([#2206](https://github.com/yschimke/compose-preview-server/issues/2206)) ([100b7d0](https://github.com/yschimke/compose-preview-server/commit/100b7d0f9503ce228659abf851db413012fb6eff))
* gate MCP comment notices on read access, escape catalog theme, sandbox SVG responses, redact sim session secret ([#2196](https://github.com/yschimke/compose-preview-server/issues/2196)) ([089538d](https://github.com/yschimke/compose-preview-server/commit/089538dea0c732c2826d0c493b1024eec965ce4f))
* **oauth:** send pre-consent authorization errors back only to loopback clients ([#2203](https://github.com/yschimke/compose-preview-server/issues/2203)) ([5cbd62c](https://github.com/yschimke/compose-preview-server/commit/5cbd62c4f18229b603947b0c62d8d2c1f8689206))

## [3.211.0](https://github.com/yschimke/compose-preview-server/compare/v3.210.0...v3.211.0) (2026-12-02)


### Features

* **serve:** offer the rust-gpui Remote Compose player and bake rc-gpui-render ([#2192](https://github.com/yschimke/compose-preview-server/issues/2192)) ([1fee4a2](https://github.com/yschimke/compose-preview-server/commit/1fee4a257edb1d7b81c93bdfb047d36ec5ebeacc))

## [3.210.0](https://github.com/yschimke/compose-preview-server/compare/v3.209.0...v3.210.0) (2026-12-01)


### Bug Fixes

* **deps:** update compose-ai-tools to 2.107.3, compose-preview-daemon to 3.30.0 and contracts to 3.48.0 ([#2191](https://github.com/yschimke/compose-preview-server/issues/2191)) ([6538810](https://github.com/yschimke/compose-preview-server/commit/6538810affab02ed09d453a461a70e3ce985149c))
* **deps:** update compose-multiplatform to v1.13.0 ([#2188](https://github.com/yschimke/compose-preview-server/issues/2188)) ([228b6d6](https://github.com/yschimke/compose-preview-server/commit/228b6d6818695079110df5bf961ebfa67a7f2ed8))

## [3.209.0](https://github.com/yschimke/compose-preview-server/compare/v3.208.0...v3.209.0) (2026-12-01)


### Bug Fixes

* **deps:** take compose-ai-tools 2.107.2 and android-simulator 0.13.0 ([#2186](https://github.com/yschimke/compose-preview-server/issues/2186)) ([a40ffe7](https://github.com/yschimke/compose-preview-server/commit/a40ffe7967a79de088620bf969581bef13ea1bfa))

## [3.208.0](https://github.com/yschimke/compose-preview-server/compare/v3.207.0...v3.208.0) (2026-12-01)


### Bug Fixes

* **serve:** reload catalogs released from the render guest ([#2182](https://github.com/yschimke/compose-preview-server/issues/2182)) ([abc241e](https://github.com/yschimke/compose-preview-server/commit/abc241efa43ff5225bf7da4f13d21abe869b7f28))
* **serve:** show a trusted branch's runner on GET /admin/trust ([#2185](https://github.com/yschimke/compose-preview-server/issues/2185)) ([6027fe5](https://github.com/yschimke/compose-preview-server/commit/6027fe55e4f2576eb6624e1400fe03b946dc4f22))

## [3.207.0](https://github.com/yschimke/compose-preview-server/compare/v3.206.0...v3.207.0) (2026-12-01)


### Features

* **serve:** keep a trust entry's runner through the admin API ([#2178](https://github.com/yschimke/compose-preview-server/issues/2178)) ([f1d95f7](https://github.com/yschimke/compose-preview-server/commit/f1d95f76924a3de2a30da925bbe7149711ac5803))
* **serve:** render live lanes of guest-only producers through render-run ([#2176](https://github.com/yschimke/compose-preview-server/issues/2176)) ([c6ca518](https://github.com/yschimke/compose-preview-server/commit/c6ca5189045847d10a10ed6fbd6c2bdfa5af522e))
* **serve:** summary view of the UI-builder catalog list ([#2177](https://github.com/yschimke/compose-preview-server/issues/2177)) ([df679c1](https://github.com/yschimke/compose-preview-server/commit/df679c1b4761cf8fa0c21f6ff2ceb72a04166068))


### Bug Fixes

* **deploy:** take lib-simulator and lib-dex2jar from android-simulator, not compose-ai-tools ([#2174](https://github.com/yschimke/compose-preview-server/issues/2174)) ([20972fb](https://github.com/yschimke/compose-preview-server/commit/20972fbc66be7b4b99a96810ef9d41d771ea36f3))
* **deps:** update dependency ee.schimke.composeai:compose-ai-tools-bom to v2.107.0 ([#2175](https://github.com/yschimke/compose-preview-server/issues/2175)) ([ada011f](https://github.com/yschimke/compose-preview-server/commit/ada011fd058b871b35d470d25f7cb7561c2b4850))


### Performance Improvements

* **serve:** revalidatable GET for the UI-builder catalog list and templates ([#2172](https://github.com/yschimke/compose-preview-server/issues/2172)) ([a689718](https://github.com/yschimke/compose-preview-server/commit/a6897180bbecee6f8a991b0023adc294f7aa5981))

## [3.206.0](https://github.com/yschimke/compose-preview-server/compare/v3.205.0...v3.206.0) (2026-11-30)


### ⚠ BREAKING CHANGES

* **playground:** fail closed when a public host's compile jail cannot contain ([#2161](https://github.com/yschimke/compose-preview-server/issues/2161))

### Features

* **simulator-service:** let repository collaborators run apps, and admit members only ([#2169](https://github.com/yschimke/compose-preview-server/issues/2169)) ([0f7163e](https://github.com/yschimke/compose-preview-server/commit/0f7163e64f646b0380f4ac0a97b803d65c5512a4))
* **simulator-service:** list the apps a visitor may run at / ([#2158](https://github.com/yschimke/compose-preview-server/issues/2158)) ([d347168](https://github.com/yschimke/compose-preview-server/commit/d34716832f2bde0c3fc3075f5e952b80fbdcc9cc))
* **simulator-service:** test devices and data per app, and Bluetooth for the operator tier ([#2157](https://github.com/yschimke/compose-preview-server/issues/2157)) ([a2cf435](https://github.com/yschimke/compose-preview-server/commit/a2cf4355dcbc18cf570b026a6fb2b56c5f0fd0d3))
* **watchface:** send a bearer token to the watchface-push server ([#2159](https://github.com/yschimke/compose-preview-server/issues/2159)) ([5397fdf](https://github.com/yschimke/compose-preview-server/commit/5397fdf60280d3dfa4c44cfd013909f5ece147de))


### Bug Fixes

* **deps:** update dependency ee.schimke.composeai:compose-ai-tools-bom to v2.106.0 ([#2167](https://github.com/yschimke/compose-preview-server/issues/2167)) ([7b3d3cf](https://github.com/yschimke/compose-preview-server/commit/7b3d3cf6c0a95300eb9481b398faec761a7b0285))
* **deps:** update dependency ee.schimke.composeai:livery-bom to v0.27.0 ([#2168](https://github.com/yschimke/compose-preview-server/issues/2168)) ([dd87611](https://github.com/yschimke/compose-preview-server/commit/dd8761196179d19debaa70db85a9b051674fb11b))
* **docs:** require GitHub sign-in to upload a document on a public host ([#2160](https://github.com/yschimke/compose-preview-server/issues/2160)) ([cc608a9](https://github.com/yschimke/compose-preview-server/commit/cc608a9a0bbb6de00e0dcbc4dff38ef3857b85ca))
* **playground:** fail closed when a public host's compile jail cannot contain ([#2161](https://github.com/yschimke/compose-preview-server/issues/2161)) ([eca7aa1](https://github.com/yschimke/compose-preview-server/commit/eca7aa13c1c867a62b75591e1dca2f6357800587))
* **ui-builder:** bound the bundle-export listing's zip read ([#2163](https://github.com/yschimke/compose-preview-server/issues/2163)) ([1c387d8](https://github.com/yschimke/compose-preview-server/commit/1c387d8e9e6776a3bd8617eb4e8c6d0113e411f4))

## [3.205.0](https://github.com/yschimke/compose-preview-server/compare/v3.204.0...v3.205.0) (2026-11-30)


### Features

* **simulator-service:** run on simulator-launch 0.9.0, the hardened jail and bounded host reads ([#2155](https://github.com/yschimke/compose-preview-server/issues/2155)) ([29f7c41](https://github.com/yschimke/compose-preview-server/commit/29f7c41a72c3af6233688ea71d07aa95fea047ac))

## [3.204.0](https://github.com/yschimke/compose-preview-server/compare/v3.203.0...v3.204.0) (2026-11-29)


### Features

* **simulator-service:** publish its distribution with each release, for sim.coo.ee's host and guest ([#2154](https://github.com/yschimke/compose-preview-server/issues/2154)) ([fe39830](https://github.com/yschimke/compose-preview-server/commit/fe398307cfc5fb3de88df85a181efb90ac6a3115))
* **simulator-service:** run simulators in sim-run, a separate process that holds no secret ([#2152](https://github.com/yschimke/compose-preview-server/issues/2152)) ([0ad434e](https://github.com/yschimke/compose-preview-server/commit/0ad434ece71e66bcf1ca30763987e578c065c254))
* **simulator:** run registered APKs as phone, watch and paired sessions, embeddable ([#2148](https://github.com/yschimke/compose-preview-server/issues/2148)) ([f795c3d](https://github.com/yschimke/compose-preview-server/commit/f795c3d8a52861606c99c5ab6d40d09d279309f2))
* **simulator:** start sessions through AppSimulatorLauncher, not the CLI ([#2149](https://github.com/yschimke/compose-preview-server/issues/2149)) ([471c34c](https://github.com/yschimke/compose-preview-server/commit/471c34cd1f46d469d9397f09704945ed8158ef52))


### Bug Fixes

* **deps:** update rc-players ([#2144](https://github.com/yschimke/compose-preview-server/issues/2144)) ([d186dc7](https://github.com/yschimke/compose-preview-server/commit/d186dc784781a05970dc1fb59138e5d67ee67b81))
* **deps:** update rc-players to v3 ([#2141](https://github.com/yschimke/compose-preview-server/issues/2141)) ([4f1a661](https://github.com/yschimke/compose-preview-server/commit/4f1a66128c13df17059219afec97e799edf7b87c))
* **mcp-app:** handle pending render results in compose-preview-viewer ([#2142](https://github.com/yschimke/compose-preview-server/issues/2142)) ([978abd6](https://github.com/yschimke/compose-preview-server/commit/978abd69c500065b1989e9fd1462f7abea0ed648))
* **mcp-app:** preserve variant choices across pending live renders ([#2145](https://github.com/yschimke/compose-preview-server/issues/2145)) ([c8241b2](https://github.com/yschimke/compose-preview-server/commit/c8241b276e942457440ddae75f6e0f325bca6982))
* **serve-auth:** browse and agent-grant cookies are __Host- over HTTPS, so a sibling host cannot plant them ([#2153](https://github.com/yschimke/compose-preview-server/issues/2153)) ([249c752](https://github.com/yschimke/compose-preview-server/commit/249c752cc81e9b55e5a8f1c4f250d8a0c70a8a00))

## [3.203.0](https://github.com/yschimke/compose-preview-server/compare/v3.202.0...v3.203.0) (2026-11-26)


### Bug Fixes

* **deps:** update ktor to v3.6.2 ([#2139](https://github.com/yschimke/compose-preview-server/issues/2139)) ([0bd67fe](https://github.com/yschimke/compose-preview-server/commit/0bd67fefdc55f49d9f6a173d03838846f419c22a))
* **image:** trim every JVM's native heap once a minute ([#2137](https://github.com/yschimke/compose-preview-server/issues/2137)) ([a2837e6](https://github.com/yschimke/compose-preview-server/commit/a2837e60503f662063f6757551f584b176447b4c))

## [3.202.0](https://github.com/yschimke/compose-preview-server/compare/v3.201.0...v3.202.0) (2026-11-25)


### Performance Improvements

* stop page views booting catalog daemons, cap the server heap, report memory on /status ([#2135](https://github.com/yschimke/compose-preview-server/issues/2135)) ([df8f2bc](https://github.com/yschimke/compose-preview-server/commit/df8f2bc4dee54a4c656a31d06c65a444691e8fa6))

## [3.201.0](https://github.com/yschimke/compose-preview-server/compare/v3.200.0...v3.201.0) (2026-11-25)


### Bug Fixes

* **deps:** update dependency ee.schimke.composeai:compose-ai-tools-bom to v2.104.0 ([#2125](https://github.com/yschimke/compose-preview-server/issues/2125)) ([ee25fb0](https://github.com/yschimke/compose-preview-server/commit/ee25fb093184b3130d8a8f5542a094ed0ca9a81a))
* **deps:** update dependency org.robolectric:robolectric to v4.18.1 ([#2131](https://github.com/yschimke/compose-preview-server/issues/2131)) ([f1ac3d4](https://github.com/yschimke/compose-preview-server/commit/f1ac3d4d7664fe81adeea8b3d8aac07ca658175a))
* **image:** exit the server JVM on OutOfMemoryError ([#2129](https://github.com/yschimke/compose-preview-server/issues/2129)) ([29cf493](https://github.com/yschimke/compose-preview-server/commit/29cf493ffb2e67ca442c664752120f3f6ab09c61))
* opt thumbnails and ?placeholders=allow into UI-builder placeholders ([#2130](https://github.com/yschimke/compose-preview-server/issues/2130)) ([c824038](https://github.com/yschimke/compose-preview-server/commit/c82403859979949da4c497619a76737961d381ee))

## [3.200.0](https://github.com/yschimke/compose-preview-server/compare/v3.199.0...v3.200.0) (2026-11-24)


### Bug Fixes

* **deps:** update dependency ee.schimke.composeai:compose-ai-tools-bom to v2.103.1 ([#2118](https://github.com/yschimke/compose-preview-server/issues/2118)) ([cade7f7](https://github.com/yschimke/compose-preview-server/commit/cade7f775303db1781eca2f5e8e9e926f7ca6313))
* **deps:** update dependency ee.schimke.composeai:compose-preview-contracts-bom to v3.47.0 ([#2120](https://github.com/yschimke/compose-preview-server/issues/2120)) ([ed32b83](https://github.com/yschimke/compose-preview-server/commit/ed32b834f88022be65b44864c7d0e3a08f0b85fd))
* **deps:** update dependency ee.schimke.composeai:compose-preview-daemon-bom to v3.29.1 ([#2119](https://github.com/yschimke/compose-preview-server/issues/2119)) ([0d0eb59](https://github.com/yschimke/compose-preview-server/commit/0d0eb594258efcc389179a516c9b1127d39e98bb))
* **deps:** update dependency ee.schimke.composeai:livery-bom to v0.26.0 ([#2121](https://github.com/yschimke/compose-preview-server/issues/2121)) ([537cdfd](https://github.com/yschimke/compose-preview-server/commit/537cdfd0bbf354e50e404efa65218236a192ea9b))


### Performance Improvements

* **ui-builder:** keep a hosted compiler's refusal of a document like its answer ([#2115](https://github.com/yschimke/compose-preview-server/issues/2115)) ([dbb96b3](https://github.com/yschimke/compose-preview-server/commit/dbb96b3f2c680383ce6e6bd03e6c431d044c8549))

## [3.199.0](https://github.com/yschimke/compose-preview-server/compare/v3.198.0...v3.199.0) (2026-11-24)


### Bug Fixes

* **deps:** update dependency ee.schimke.composeai:compose-preview-ui-builder-bom to v3.157.0 ([#2108](https://github.com/yschimke/compose-preview-server/issues/2108)) ([edc566f](https://github.com/yschimke/compose-preview-server/commit/edc566fcb1f03b87cc9bc41697cffbe0af5664ea))
* **deps:** update dependency ee.schimke.composeai:compose-preview-ui-builder-bom to v3.158.0 ([#2112](https://github.com/yschimke/compose-preview-server/issues/2112)) ([dae7fe2](https://github.com/yschimke/compose-preview-server/commit/dae7fe2302b22fbae456ad5312a42c9600781b2a))
* **mcp-app:** draw _meta['composePreview/png'] when tool results omit inline images ([#2107](https://github.com/yschimke/compose-preview-server/issues/2107)) ([d3a49e9](https://github.com/yschimke/compose-preview-server/commit/d3a49e991e2450058320fc64d8652ee45e21ca1b))

## [3.198.0](https://github.com/yschimke/compose-preview-server/compare/v3.197.0...v3.198.0) (2026-11-24)


### Features

* **ui-builder:** let readers compile a supplied document to rc, behind uiBuilder.anonymousDocumentExport ([#2106](https://github.com/yschimke/compose-preview-server/issues/2106)) ([078a862](https://github.com/yschimke/compose-preview-server/commit/078a862bff92b435b1c671d43c1d73a388a9644c))


### Bug Fixes

* **deps:** update dependency ee.schimke.composeai:compose-preview-ui-builder-bom to v3.156.0 ([#2104](https://github.com/yschimke/compose-preview-server/issues/2104)) ([d1cca77](https://github.com/yschimke/compose-preview-server/commit/d1cca77999c79e242949a7b78f9e123369268992))

## [3.197.0](https://github.com/yschimke/compose-preview-server/compare/v3.196.0...v3.197.0) (2026-11-23)


### Performance Improvements

* **ui-builder:** compile a document format's content once, not once per request ([#2102](https://github.com/yschimke/compose-preview-server/issues/2102)) ([3698089](https://github.com/yschimke/compose-preview-server/commit/3698089781de4e9c3739602d731df631a74f13f7))

## [3.196.0](https://github.com/yschimke/compose-preview-server/compare/v3.195.0...v3.196.0) (2026-11-23)


### Features

* **ui-builder:** serve Remote Compose document export, with compose-ui-builder 3.155.0 ([#2100](https://github.com/yschimke/compose-preview-server/issues/2100)) ([3bd3f59](https://github.com/yschimke/compose-preview-server/commit/3bd3f59f8e13c3fafb8597fdeda2eb9bf04ab2d7))


### Bug Fixes

* **deps:** update dependency ee.schimke.composeai:compose-preview-ui-builder-bom to v3.150.0 ([#2096](https://github.com/yschimke/compose-preview-server/issues/2096)) ([757f2d9](https://github.com/yschimke/compose-preview-server/commit/757f2d9ab04832059a136b0d4c5adb154f245c53))
* **deps:** update dependency ee.schimke.composeai:compose-preview-ui-builder-bom to v3.151.0 ([#2098](https://github.com/yschimke/compose-preview-server/issues/2098)) ([da9a2c2](https://github.com/yschimke/compose-preview-server/commit/da9a2c2a4c3e00d758c4c65f878f6e6d53af8fe3))
* **deps:** update dependency ee.schimke.composeai:compose-preview-ui-builder-bom to v3.154.0 ([#2101](https://github.com/yschimke/compose-preview-server/issues/2101)) ([5649d68](https://github.com/yschimke/compose-preview-server/commit/5649d68713372fe315637ae19fa69a05d0c20766))
* **deps:** update dependency ee.schimke.composeai:livery-server to v0.23.0 ([#2099](https://github.com/yschimke/compose-preview-server/issues/2099)) ([8a8259b](https://github.com/yschimke/compose-preview-server/commit/8a8259bf5cf34fe5cfebf4a7a6d53418bcfdf86e))

## [3.195.0](https://github.com/yschimke/compose-preview-server/compare/v3.194.0...v3.195.0) (2026-11-22)


### Bug Fixes

* **deps:** update dependency ee.schimke.composeai:compose-preview-contracts-bom to v3.46.0 ([#2028](https://github.com/yschimke/compose-preview-server/issues/2028)) ([73d897d](https://github.com/yschimke/compose-preview-server/commit/73d897d6efac90cd9217d829ed18df76b1e64c4c))
* give the ui-builder role the image repository its session fingerprint needs ([#2095](https://github.com/yschimke/compose-preview-server/issues/2095)) ([a3d224e](https://github.com/yschimke/compose-preview-server/commit/a3d224e4e01a42ba311ac882750bdae2b9d99d76))

## [3.194.0](https://github.com/yschimke/compose-preview-server/compare/v3.193.0...v3.194.0) (2026-11-22)


### Bug Fixes

* **deps:** update compose-ui-builder to 3.149.0 ([#2090](https://github.com/yschimke/compose-preview-server/issues/2090)) ([2564df7](https://github.com/yschimke/compose-preview-server/commit/2564df7101760ec334752a5d40e3ef349ab1937e))

## [3.193.0](https://github.com/yschimke/compose-preview-server/compare/v3.192.0...v3.193.0) (2026-11-22)


### Features

* answer credential-less gated MCP tool calls with HTTP 401 ([#2083](https://github.com/yschimke/compose-preview-server/issues/2083)) ([97803cb](https://github.com/yschimke/compose-preview-server/commit/97803cb35795f4da9e76a6e860f4503876672e36))
* make the UI-builder device presets public and CORS-open ([#2087](https://github.com/yschimke/compose-preview-server/issues/2087)) ([caa1619](https://github.com/yschimke/compose-preview-server/commit/caa161904e431a766786afb82590cdbbe734321f))
* serve the UI Builder editor as an MCP App for server designs ([#2086](https://github.com/yschimke/compose-preview-server/issues/2086)) ([b0cd54b](https://github.com/yschimke/compose-preview-server/commit/b0cd54b1b33ac9cd6322ca4b6a791e8261477d47))


### Bug Fixes

* **deps:** update dependency ee.schimke.composeai:compose-preview-ui-builder-bom to v3.148.0 ([#2089](https://github.com/yschimke/compose-preview-server/issues/2089)) ([02ec6fc](https://github.com/yschimke/compose-preview-server/commit/02ec6fc7cec58c5fce8cc4efb605d21688a53c2c))

## [3.192.0](https://github.com/yschimke/compose-preview-server/compare/v3.191.0...v3.192.0) (2026-11-22)


### Bug Fixes

* **deps:** update compose-ui-builder to 3.147.0 ([#2080](https://github.com/yschimke/compose-preview-server/issues/2080)) ([49494ba](https://github.com/yschimke/compose-preview-server/commit/49494ba27ee90160d5d23bcea46b5c770bc17cb9))

## [3.191.0](https://github.com/yschimke/compose-preview-server/compare/v3.190.0...v3.191.0) (2026-11-22)


### Features

* compile a Kobento design's .rc through Kobento's convert ([#2071](https://github.com/yschimke/compose-preview-server/issues/2071)) ([2e2b3fd](https://github.com/yschimke/compose-preview-server/commit/2e2b3fd897682b79e7649a0c0e7bb0ab86bd58bb))


### Bug Fixes

* **deps:** update dependency ee.schimke.composeai:compose-ai-tools-bom to v2.103.0 ([#2078](https://github.com/yschimke/compose-preview-server/issues/2078)) ([7f411d7](https://github.com/yschimke/compose-preview-server/commit/7f411d78a15aadff9d8ad65e64a73b72e34b22c4))
* **deps:** update dependency ee.schimke.composeai:livery-server to v0.22.0 ([#2079](https://github.com/yschimke/compose-preview-server/issues/2079)) ([6772b92](https://github.com/yschimke/compose-preview-server/commit/6772b925f3b3ca11ade8597ecff08171d617c29a))
* **deps:** update watchface-tools to v0.12.1 ([#2077](https://github.com/yschimke/compose-preview-server/issues/2077)) ([1edc2a5](https://github.com/yschimke/compose-preview-server/commit/1edc2a554c9ee41692f61ac25bec96d772361731))

## [3.190.0](https://github.com/yschimke/compose-preview-server/compare/v3.189.0...v3.190.0) (2026-11-21)


### Features

* **deploy:** add ui-builder serve role and compose-preview-ui-builder image ([#2072](https://github.com/yschimke/compose-preview-server/issues/2072)) ([1ac08b5](https://github.com/yschimke/compose-preview-server/commit/1ac08b57fc4b559781e3381c22da450950b12d5b))
* **deploy:** support SERVE_UI_BUILDER_EXTERNAL=1 to disable UI Builder on preview ([#2074](https://github.com/yschimke/compose-preview-server/issues/2074)) ([d1195c2](https://github.com/yschimke/compose-preview-server/commit/d1195c262384917b1457ab82cfc0f842ec826388))


### Bug Fixes

* **deps:** update watchface-tools to v0.12.0 ([#2024](https://github.com/yschimke/compose-preview-server/issues/2024)) ([0951f5f](https://github.com/yschimke/compose-preview-server/commit/0951f5fe304c8d9113ce8c2448067d4a29e00a83))

## [3.189.0](https://github.com/yschimke/compose-preview-server/compare/v3.188.0...v3.189.0) (2026-11-21)


### Features

* **deploy:** split compose-preview-playground image target with bubblewrap ([#2068](https://github.com/yschimke/compose-preview-server/issues/2068)) ([bb238cd](https://github.com/yschimke/compose-preview-server/commit/bb238cdd4f8df1cd77f564e69001a691983049d3))
* extract standalone :livery-host module from :server ([#2060](https://github.com/yschimke/compose-preview-server/issues/2060)) ([7aac34c](https://github.com/yschimke/compose-preview-server/commit/7aac34c67e8794c31ca319d89fb640c200a57804))
* publish standalone compose-preview-livery-host tarball and image ([#2064](https://github.com/yschimke/compose-preview-server/issues/2064)) ([1f8048c](https://github.com/yschimke/compose-preview-server/commit/1f8048c4726a1c03979cde60176d61cbae78f147))
* **watchface:** delegate validation and push packaging to WATCHFACE_PUSH_SERVER_URL ([#2067](https://github.com/yschimke/compose-preview-server/issues/2067)) ([83b2036](https://github.com/yschimke/compose-preview-server/commit/83b2036603448d8a7002cad07308b16935ebda17))


### Bug Fixes

* **deps:** update dependency ee.schimke.composeai:compose-preview-daemon-bom to v3.28.2 ([#2065](https://github.com/yschimke/compose-preview-server/issues/2065)) ([3a0b8ba](https://github.com/yschimke/compose-preview-server/commit/3a0b8bae3452e9a2d75e41fedb7807a6aa913653))
* **watchface:** keep push-server /readyz probes non-blocking and cached ([#2070](https://github.com/yschimke/compose-preview-server/issues/2070)) ([42a9d24](https://github.com/yschimke/compose-preview-server/commit/42a9d24bf8ae669f9fedbfe237d53cfb85f96268))

## [3.188.0](https://github.com/yschimke/compose-preview-server/compare/v3.187.0...v3.188.0) (2026-11-21)


### Bug Fixes

* **deps:** update contracts to 3.45.0 and handle the Kobento export format ([#2055](https://github.com/yschimke/compose-preview-server/issues/2055)) ([60c46e9](https://github.com/yschimke/compose-preview-server/commit/60c46e9b273a4e1e40c5e3e5c7389b0ef1515116))
* **deps:** update dependency ee.schimke.composeai:compose-preview-ui-builder-bom to v3.143.0 ([#1957](https://github.com/yschimke/compose-preview-server/issues/1957)) ([658cb9a](https://github.com/yschimke/compose-preview-server/commit/658cb9ae72c06d9c695a3960fbe1c6f490bd6a44))
* **deps:** update the UI Builder to 3.144.0 ([#2061](https://github.com/yschimke/compose-preview-server/issues/2061)) ([b8aa615](https://github.com/yschimke/compose-preview-server/commit/b8aa615eae96b127150e4102dece976836b7bd94))

## [3.187.0](https://github.com/yschimke/compose-preview-server/compare/v3.186.0...v3.187.0) (2026-11-20)


### Features

* declare MCP ToolAnnotations and catalog outputSchemas ([#2044](https://github.com/yschimke/compose-preview-server/issues/2044)) ([8317a39](https://github.com/yschimke/compose-preview-server/commit/8317a390fc185269f67d4bf276e9bda2ab185537))

## [3.186.0](https://github.com/yschimke/compose-preview-server/compare/v3.185.0...v3.186.0) (2026-11-20)


### Features

* **ui-builder:** draw a watch face over time in ui_builder_view ([#2045](https://github.com/yschimke/compose-preview-server/issues/2045)) ([36f01de](https://github.com/yschimke/compose-preview-server/commit/36f01de46650ce86303682b52bab1f5ca2c2e826))


### Bug Fixes

* **deps:** update dependency ee.schimke.composeai:compose-ai-tools-bom to v2.101.1 ([#2048](https://github.com/yschimke/compose-preview-server/issues/2048)) ([12cb3b3](https://github.com/yschimke/compose-preview-server/commit/12cb3b32b2b31ec80fe1378109f770f30d0aa712))
* **deps:** update dependency ee.schimke.composeai:compose-preview-daemon-bom to v3.28.1 ([#2049](https://github.com/yschimke/compose-preview-server/issues/2049)) ([d9777bf](https://github.com/yschimke/compose-preview-server/commit/d9777bfce7a876aa4a3fbd9e6811013f1cea848b))
* **deps:** update the UI Builder to 3.141.0 ([#2047](https://github.com/yschimke/compose-preview-server/issues/2047)) ([45555bf](https://github.com/yschimke/compose-preview-server/commit/45555bf0517b2a0f2a949975081eb0a27dcb3400))

## [3.185.0](https://github.com/yschimke/compose-preview-server/compare/v3.184.0...v3.185.0) (2026-11-20)


### Bug Fixes

* **deps:** update compose-ai-tools to 2.101.1 ([#2041](https://github.com/yschimke/compose-preview-server/issues/2041)) ([ed01fed](https://github.com/yschimke/compose-preview-server/commit/ed01fed040a195758c341cc07127c1afd18fa882))
* **deps:** update watchface-tools to 0.11.0 ([#2043](https://github.com/yschimke/compose-preview-server/issues/2043)) ([2ea06d6](https://github.com/yschimke/compose-preview-server/commit/2ea06d6e760f95f51687b7beaf86c0361e839b1c))

## [3.184.0](https://github.com/yschimke/compose-preview-server/compare/v3.183.0...v3.184.0) (2026-11-19)


### Features

* **serve:** run watch-face validation by default, on explicit request only ([#2039](https://github.com/yschimke/compose-preview-server/issues/2039)) ([fb67f12](https://github.com/yschimke/compose-preview-server/commit/fb67f12e5b9e33bdb71fe65621d125b94d905a08))


### Bug Fixes

* **deps:** update androidx-compose to v1.0.0-alpha24 ([#2035](https://github.com/yschimke/compose-preview-server/issues/2035)) ([1abad5b](https://github.com/yschimke/compose-preview-server/commit/1abad5b40944db21eb69f90cd55f7373e56c63d1))
* **deps:** update the UI Builder to 3.140.0 ([#2040](https://github.com/yschimke/compose-preview-server/issues/2040)) ([aa9ce58](https://github.com/yschimke/compose-preview-server/commit/aa9ce58b022f167f40199463213ceb293d63bc0a))
* **dwf-preview:** tick live, report loading stages, and release abandoned sessions ([#2016](https://github.com/yschimke/compose-preview-server/issues/2016)) ([24f602e](https://github.com/yschimke/compose-preview-server/commit/24f602e4952f25d7d330e866b4bc55eb3d293dfe))
* **serve:** gate catalog dwf-apk renders on nativePreview and document watchFace ([#2037](https://github.com/yschimke/compose-preview-server/issues/2037)) ([067de40](https://github.com/yschimke/compose-preview-server/commit/067de4022892485159225f4e6e3dce8c9c41503e))

## [3.183.0](https://github.com/yschimke/compose-preview-server/compare/v3.182.0...v3.183.0) (2026-11-19)


### Features

* **agent-access:** let a grant with ui-builder-publish publish its approver's watch faces ([#2032](https://github.com/yschimke/compose-preview-server/issues/2032)) ([79d27cd](https://github.com/yschimke/compose-preview-server/commit/79d27cd36e278f7cbff15a3c216c9eea5c5a44f9))
* **watchface-push:** list faces still building, with their build, under includePending ([#2031](https://github.com/yschimke/compose-preview-server/issues/2031)) ([c854b47](https://github.com/yschimke/compose-preview-server/commit/c854b474643b9dfc7fcfb6133113f21cccc4ca0f))


### Bug Fixes

* **deps:** update the UI Builder to 3.139.0 ([#2034](https://github.com/yschimke/compose-preview-server/issues/2034)) ([c6c35c6](https://github.com/yschimke/compose-preview-server/commit/c6c35c6799ffcf3b70f7fd69e7f9ebe4d02b6fda))

## [3.182.0](https://github.com/yschimke/compose-preview-server/compare/v3.181.0...v3.182.0) (2026-11-19)


### Features

* **serve:** flags for the Native pane and the watch-face validator ([#2019](https://github.com/yschimke/compose-preview-server/issues/2019)) ([b79e9c4](https://github.com/yschimke/compose-preview-server/commit/b79e9c407394594851fbdc34df7382eb53755866))
* **ui-builder:** estimated watch-face cost after each MCP edit, on watchface-tools 0.9.0 ([#2025](https://github.com/yschimke/compose-preview-server/issues/2025)) ([93e15bc](https://github.com/yschimke/compose-preview-server/commit/93e15bcb65a7adff9f6a79ca74b5f9d7424310ce))
* **ui-builder:** ui_builder_validate_watch_face MCP tool and watch-face budget guidance ([#2018](https://github.com/yschimke/compose-preview-server/issues/2018)) ([9bdbb66](https://github.com/yschimke/compose-preview-server/commit/9bdbb66b9c4bd6dabb537ced6f53155a2c47d6b3))
* **watchface-push:** keep designs and catalog faces each on their own site ([#2023](https://github.com/yschimke/compose-preview-server/issues/2023)) ([f86a6d5](https://github.com/yschimke/compose-preview-server/commit/f86a6d5ce31877f8bb37d9bf0717763ff56e8df4))
* **watchface-push:** owner publication route, editor capability, public faces listed automatically ([#2011](https://github.com/yschimke/compose-preview-server/issues/2011)) ([d8e0dbc](https://github.com/yschimke/compose-preview-server/commit/d8e0dbc7b66736602c60088ba461f9847f1495b3))
* **watchface:** validation report per check, and kept watch install reports ([#2014](https://github.com/yschimke/compose-preview-server/issues/2014)) ([ed50516](https://github.com/yschimke/compose-preview-server/commit/ed505162ec4edf62fbd4d6afc822d9e5a9e7f8eb))


### Bug Fixes

* **agent-access:** report requested capabilities this server does not support ([#2026](https://github.com/yschimke/compose-preview-server/issues/2026)) ([a0dac68](https://github.com/yschimke/compose-preview-server/commit/a0dac6891359c48ef35415be980eecee200fb778))
* **deps:** update dependency ee.schimke.watchface:wff-packager to v0.8.0 ([#2021](https://github.com/yschimke/compose-preview-server/issues/2021)) ([0be9b83](https://github.com/yschimke/compose-preview-server/commit/0be9b8340bf6af4050d9cb79d03fdd3f47d1fd0e))
* **deps:** update the UI Builder to 3.138.0 ([#2029](https://github.com/yschimke/compose-preview-server/issues/2029)) ([6e69fb5](https://github.com/yschimke/compose-preview-server/commit/6e69fb5e38036f49727b66e921348b00481ed14f))
* **serve:** log host boots with their cause, slow requests and process stalls ([#2017](https://github.com/yschimke/compose-preview-server/issues/2017)) ([26e39b6](https://github.com/yschimke/compose-preview-server/commit/26e39b68b02bc6b5429bba90e5f9329768294d30))


### Performance Improvements

* **ui-builder:** keep stored thumbnails while the design service is slow ([#2020](https://github.com/yschimke/compose-preview-server/issues/2020)) ([2a32ce5](https://github.com/yschimke/compose-preview-server/commit/2a32ce58b6c18c0c5460dda1110963b49263d42a))
* **watchface-push:** build push APKs off the request path ([#2015](https://github.com/yschimke/compose-preview-server/issues/2015)) ([96cecb8](https://github.com/yschimke/compose-preview-server/commit/96cecb8812eb4a78c2e01814871715c8dd6338a9))

## [3.181.0](https://github.com/yschimke/compose-preview-server/compare/v3.180.0...v3.181.0) (2026-11-19)


### Features

* **ui-builder:** export watch faces as WFF source bundles ([#2012](https://github.com/yschimke/compose-preview-server/issues/2012)) ([992fcba](https://github.com/yschimke/compose-preview-server/commit/992fcba9abaa7b382aa58de7380c7b5006bb3989))


### Bug Fixes

* **deps:** update dependency ee.schimke.composeai:compose-ai-tools-bom to v2.101.0 ([#2008](https://github.com/yschimke/compose-preview-server/issues/2008)) ([1c6914a](https://github.com/yschimke/compose-preview-server/commit/1c6914a3f2c3b23923183b8f46f7b2b68c520f3a))
* **ui-builder:** package a watch face's pinned assets in dwf-preview and Watch Face Push ([#2013](https://github.com/yschimke/compose-preview-server/issues/2013)) ([15ad2eb](https://github.com/yschimke/compose-preview-server/commit/15ad2eb893b0380a79c03d311a57b8e3ed9a8c66))
* **watchface-push:** list catalog faces from the bundle on disk, not the session ([#2010](https://github.com/yschimke/compose-preview-server/issues/2010)) ([e3da4b2](https://github.com/yschimke/compose-preview-server/commit/e3da4b2217d8689c28f9710625e2fea8026ca728))

## [3.180.0](https://github.com/yschimke/compose-preview-server/compare/v3.179.0...v3.180.0) (2026-11-19)


### Bug Fixes

* **deps:** update the UI Builder to 3.137.0 ([#2006](https://github.com/yschimke/compose-preview-server/issues/2006)) ([40d7e65](https://github.com/yschimke/compose-preview-server/commit/40d7e65e29231aa4c7537fa4d0bc3e62b5e48525))
* **watchface-push:** report a catalog face the packager refuses as skipped on /status ([#2005](https://github.com/yschimke/compose-preview-server/issues/2005)) ([00719c4](https://github.com/yschimke/compose-preview-server/commit/00719c4ffb1d3bf230c8027664ce8604950ea7ef))

## [3.179.0](https://github.com/yschimke/compose-preview-server/compare/v3.178.0...v3.179.0) (2026-11-19)


### Features

* list the served catalogs' watch faces in the Watch Face Push API ([#2004](https://github.com/yschimke/compose-preview-server/issues/2004)) ([51b5247](https://github.com/yschimke/compose-preview-server/commit/51b52474ad21392202e3f604ef994beb0d3fa2df))
* serve the Wear OS push app's watch-face API at /api/watchface-push/v1 ([#1998](https://github.com/yschimke/compose-preview-server/issues/1998)) ([a2e0209](https://github.com/yschimke/compose-preview-server/commit/a2e02099ae94247d972ca388ac834457b44fe9e5))

## [3.178.0](https://github.com/yschimke/compose-preview-server/compare/v3.177.0...v3.178.0) (2026-11-18)


### Features

* **agent-grants:** keep collected grants across a restart ([#2002](https://github.com/yschimke/compose-preview-server/issues/2002)) ([041952f](https://github.com/yschimke/compose-preview-server/commit/041952fc916561ea99b99e9c77deb395a3dc63e8))
* draw watch-face previews with the real runtime through wff-packager and the exported launcher ([#1992](https://github.com/yschimke/compose-preview-server/issues/1992)) ([1b9e1d9](https://github.com/yschimke/compose-preview-server/commit/1b9e1d94b9f943437cefb136e4ccbf95167b833f))
* **ui-builder:** hand agents a ready-to-apply catalog recovery ([#2000](https://github.com/yschimke/compose-preview-server/issues/2000)) ([e1f3d2d](https://github.com/yschimke/compose-preview-server/commit/e1f3d2de601b731eb0ba1c76ff27267764de7871))


### Bug Fixes

* **deps:** update dependency ee.schimke.composeai:compose-ai-tools-bom to v2.100.0 ([#1985](https://github.com/yschimke/compose-preview-server/issues/1985)) ([6e5ca66](https://github.com/yschimke/compose-preview-server/commit/6e5ca665ec09b1c714acfb940a7f4575f0206dce))
* **deps:** update the UI Builder to 3.136.0 ([#1997](https://github.com/yschimke/compose-preview-server/issues/1997)) ([1ec70a6](https://github.com/yschimke/compose-preview-server/commit/1ec70a68ff62dd36e60e4d2ab91c1d6e52ee95de))
* **deps:** update watchface-tools to v0.4.0 ([#1995](https://github.com/yschimke/compose-preview-server/issues/1995)) ([7d8550d](https://github.com/yschimke/compose-preview-server/commit/7d8550da83a29378e967fb09c1421a8b42458e9e))
* **ui-builder:** keep large designs inside their storage budget ([#1999](https://github.com/yschimke/compose-preview-server/issues/1999)) ([44abea9](https://github.com/yschimke/compose-preview-server/commit/44abea993567fe59f870650910965594aad1233e))
* **ui-builder:** render a watch face's design matrix on Wear screens by default ([#2001](https://github.com/yschimke/compose-preview-server/issues/2001)) ([5dd9198](https://github.com/yschimke/compose-preview-server/commit/5dd9198f1660c8172d33705536f4d0d95b7cd83f))

## [3.177.0](https://github.com/yschimke/compose-preview-server/compare/v3.176.0...v3.177.0) (2026-11-18)


### Bug Fixes

* **deps:** update composeai-ui-builder to 3.135.0 ([#1993](https://github.com/yschimke/compose-preview-server/issues/1993)) ([f2c9f8c](https://github.com/yschimke/compose-preview-server/commit/f2c9f8cf3dd347dc692acdc00ee85aeb4e495814))

## [3.176.0](https://github.com/yschimke/compose-preview-server/compare/v3.175.0...v3.176.0) (2026-11-18)


### Bug Fixes

* **catalogs:** link an imported catalog's regenerate to the workflow its registration declares ([#1989](https://github.com/yschimke/compose-preview-server/issues/1989)) ([1633c58](https://github.com/yschimke/compose-preview-server/commit/1633c5820b83f1fc5a861e9159e72f6940dc35ef))
* derive the watch-face source on the server so the tab starts without editor XML ([#1990](https://github.com/yschimke/compose-preview-server/issues/1990)) ([2209b5a](https://github.com/yschimke/compose-preview-server/commit/2209b5a6214e5bdc4093a4140512647af0a535f3))

## [3.175.0](https://github.com/yschimke/compose-preview-server/compare/v3.174.0...v3.175.0) (2026-11-18)


### Bug Fixes

* **deps:** update compose-ai-tools to 2.99.3 and compose-ui-builder to 3.134.0 ([#1988](https://github.com/yschimke/compose-preview-server/issues/1988)) ([462d16f](https://github.com/yschimke/compose-preview-server/commit/462d16ffc3a8d795d795f1de5e6b339293395f6c))
* **viewer:** keep the CMP Wasm frame's shape when the snapshot failed ([#1986](https://github.com/yschimke/compose-preview-server/issues/1986)) ([4c77e5b](https://github.com/yschimke/compose-preview-server/commit/4c77e5b82c7d148d291a89f307897a42d9649605))

## [3.174.0](https://github.com/yschimke/compose-preview-server/compare/v3.173.0...v3.174.0) (2026-11-18)


### Bug Fixes

* **deps:** update compose-ai-tools to 2.99.2 ([#1984](https://github.com/yschimke/compose-preview-server/issues/1984)) ([e35ca94](https://github.com/yschimke/compose-preview-server/commit/e35ca941c244d9d30c9eaf35f45c3ebeee87a25f))
* **deps:** update dependency ee.schimke.composeai:compose-ai-tools-bom to v2.99.1 ([#1982](https://github.com/yschimke/compose-preview-server/issues/1982)) ([79c34b4](https://github.com/yschimke/compose-preview-server/commit/79c34b4639ff6f2c8fea06f693356d796dba22f4))

## [3.173.0](https://github.com/yschimke/compose-preview-server/compare/v3.172.0...v3.173.0) (2026-11-18)


### Bug Fixes

* play watch faces in the CMP Wasm lane (composeai-tools 2.99.1) ([#1980](https://github.com/yschimke/compose-preview-server/issues/1980)) ([fcfc563](https://github.com/yschimke/compose-preview-server/commit/fcfc56338b0ce847a5ff8145ab03f1fa35b8216b))

## [3.172.0](https://github.com/yschimke/compose-preview-server/compare/v3.171.0...v3.172.0) (2026-11-18)


### Bug Fixes

* **deps:** update compose-ai-tools to 2.99.0 and compose-ui-builder to 3.133.0 ([#1978](https://github.com/yschimke/compose-preview-server/issues/1978)) ([8378225](https://github.com/yschimke/compose-preview-server/commit/837822534cc359d8011b0720e66bf4e4c0b02258))

## [3.171.0](https://github.com/yschimke/compose-preview-server/compare/v3.170.0...v3.171.0) (2026-11-18)


### Bug Fixes

* **deps:** update compose-ui-builder to 3.132.0 ([#1975](https://github.com/yschimke/compose-preview-server/issues/1975)) ([19f622b](https://github.com/yschimke/compose-preview-server/commit/19f622b5b99c8977110e14c0c0134272d727ee71))

## [3.170.0](https://github.com/yschimke/compose-preview-server/compare/v3.169.0...v3.170.0) (2026-11-18)


### Bug Fixes

* **deps:** update compose-ai-tools to 2.98.3 ([#1972](https://github.com/yschimke/compose-preview-server/issues/1972)) ([edf1516](https://github.com/yschimke/compose-preview-server/commit/edf15161285239374dc91c2835a48f05f944c0e7))

## [3.169.0](https://github.com/yschimke/compose-preview-server/compare/v3.168.0...v3.169.0) (2026-11-18)


### Bug Fixes

* **deps:** update compose-ai-tools to 2.98.2 ([#1970](https://github.com/yschimke/compose-preview-server/issues/1970)) ([0e4b015](https://github.com/yschimke/compose-preview-server/commit/0e4b015757ea911518293fdf41e4cb02433dbb96))

## [3.168.0](https://github.com/yschimke/compose-preview-server/compare/v3.167.0...v3.168.0) (2026-11-18)


### Bug Fixes

* **deps:** update compose-ai-tools to 2.98.1 ([#1967](https://github.com/yschimke/compose-preview-server/issues/1967)) ([7e3395d](https://github.com/yschimke/compose-preview-server/commit/7e3395d06ec75613ef8ae818bebe43f570ac636c))

## [3.167.0](https://github.com/yschimke/compose-preview-server/compare/v3.166.0...v3.167.0) (2026-11-18)


### Features

* **server:** android-dwf native surface streamed from the DWF runtime daemon ([#1961](https://github.com/yschimke/compose-preview-server/issues/1961)) ([d24a0c6](https://github.com/yschimke/compose-preview-server/commit/d24a0c6f1a0c676d6c2b052c8cc8dcb967632e81))


### Bug Fixes

* **deps:** update compose-ai-tools to 2.98.0 ([#1966](https://github.com/yschimke/compose-preview-server/issues/1966)) ([692d759](https://github.com/yschimke/compose-preview-server/commit/692d7599911ca017059c4920e435cd3579e15e92))
* **serve:** build when a watch-face module's changed path is a directory ([#1962](https://github.com/yschimke/compose-preview-server/issues/1962)) ([50006ab](https://github.com/yschimke/compose-preview-server/commit/50006ab5a070f44b1fc551d47427a489bc8c63c2))

## [3.166.0](https://github.com/yschimke/compose-preview-server/compare/v3.165.0...v3.166.0) (2026-11-17)


### Features

* **serve:** hot-reload a watch-face module's resources without a build ([#1958](https://github.com/yschimke/compose-preview-server/issues/1958)) ([e002dfc](https://github.com/yschimke/compose-preview-server/commit/e002dfc548878f554dcc669ed144389bf39a7866))


### Bug Fixes

* **deps:** update composeai-tools to 2.95.3 ([#1954](https://github.com/yschimke/compose-preview-server/issues/1954)) ([3408dfa](https://github.com/yschimke/compose-preview-server/commit/3408dfaddd7729f0042592e3b4d3bea22835e520))
* **deps:** update dependency ee.schimke.composeai:compose-ai-tools-bom to v2.95.3 ([#1956](https://github.com/yschimke/compose-preview-server/issues/1956)) ([bcf05fc](https://github.com/yschimke/compose-preview-server/commit/bcf05fcb0c1f42e3a845de03124ad24ac58ceb84))
* **deps:** update dependency ee.schimke.composeai:compose-ai-tools-bom to v2.96.0 ([#1960](https://github.com/yschimke/compose-preview-server/issues/1960)) ([2225315](https://github.com/yschimke/compose-preview-server/commit/2225315278593133f0507f4bc127212b1f817692))

## [3.165.0](https://github.com/yschimke/compose-preview-server/compare/v3.164.0...v3.165.0) (2026-11-17)


### Bug Fixes

* **deploy:** use Android SDK platform android-36 for Robolectric 4.17 simulator ([#1949](https://github.com/yschimke/compose-preview-server/issues/1949)) ([56f66ab](https://github.com/yschimke/compose-preview-server/commit/56f66ab5b1d93666386846a5828a5520aea0fd12))
* **deps:** update composeai-tools to 2.95.1 ([#1952](https://github.com/yschimke/compose-preview-server/issues/1952)) ([7b4103d](https://github.com/yschimke/compose-preview-server/commit/7b4103dbc52329dcb19a4fbaaaab202604d4fa1f))
* **deps:** update dependency ee.schimke.composeai:compose-ai-tools-bom to v2.95.0 ([#1950](https://github.com/yschimke/compose-preview-server/issues/1950)) ([df03032](https://github.com/yschimke/compose-preview-server/commit/df03032d4ba198d98a8cb2b685d245b093acf3d5))
* **deps:** update dependency ee.schimke.composeai:compose-ai-tools-bom to v2.95.2 ([#1953](https://github.com/yschimke/compose-preview-server/issues/1953)) ([53a0f27](https://github.com/yschimke/compose-preview-server/commit/53a0f272ae34827d10ad8be17fc4195cd891bc63))

## [3.164.0](https://github.com/yschimke/compose-preview-server/compare/v3.163.0...v3.164.0) (2026-11-16)


### Bug Fixes

* **deps:** update dependency ee.schimke.composeai:compose-ai-tools-bom to v2.94.1 ([#1947](https://github.com/yschimke/compose-preview-server/issues/1947)) ([443fabe](https://github.com/yschimke/compose-preview-server/commit/443fabecc1b31bcd0d76d50c7a51c38b7e3ec44e))

## [3.163.0](https://github.com/yschimke/compose-preview-server/compare/v3.162.0...v3.163.0) (2026-11-15)


### Features

* **serve:** add GET/PUT/DELETE /admin/dwf-runtime and entrypoint auto-wiring ([#1945](https://github.com/yschimke/compose-preview-server/issues/1945)) ([c8b71ba](https://github.com/yschimke/compose-preview-server/commit/c8b71baddb1c7ce9381539b3a746c055d3886a65))


### Bug Fixes

* **deps:** update dependency ee.schimke.composeai:compose-ai-tools-bom to v2.94.0 ([#1944](https://github.com/yschimke/compose-preview-server/issues/1944)) ([ad4d360](https://github.com/yschimke/compose-preview-server/commit/ad4d360a75bf49de48ff06f877dcbf7cb35bb295))
* **deps:** update dependency ee.schimke.composeai:compose-preview-daemon-bom to v3.28.0 ([#1941](https://github.com/yschimke/compose-preview-server/issues/1941)) ([c9ed536](https://github.com/yschimke/compose-preview-server/commit/c9ed5366140ade000d681863846014810605102b))
* **deps:** update dependency ee.schimke.composeai:livery-server to v0.15.0 ([#1942](https://github.com/yschimke/compose-preview-server/issues/1942)) ([c011e23](https://github.com/yschimke/compose-preview-server/commit/c011e231fdd665855c8a846806f20b8416218756))
* **serve:** reject HEAD probes and guard cold replay on default dwf-apk renders ([#1940](https://github.com/yschimke/compose-preview-server/issues/1940)) ([f6c15dc](https://github.com/yschimke/compose-preview-server/commit/f6c15dc18a7af0661ca533d0ee3883bcfd471847))

## [3.162.0](https://github.com/yschimke/compose-preview-server/compare/v3.161.0...v3.162.0) (2026-11-15)


### Features

* **watchface:** add dwf-apk daemon backend and structured DWF overrides ([#1937](https://github.com/yschimke/compose-preview-server/issues/1937)) ([8fb67dd](https://github.com/yschimke/compose-preview-server/commit/8fb67dd0fdecd3c8839693dc410d94246c032ae6))


### Bug Fixes

* **deps:** update dependency ee.schimke.composeai:compose-ai-tools-bom to v2.93.0 ([#1938](https://github.com/yschimke/compose-preview-server/issues/1938)) ([7b5d26e](https://github.com/yschimke/compose-preview-server/commit/7b5d26e67f3d23ab8b1b1fb2e7c39226e7abbb25))

## [3.161.0](https://github.com/yschimke/compose-preview-server/compare/v3.160.0...v3.161.0) (2026-11-14)


### Bug Fixes

* defer startup cache sweeps until initial catalog load completes ([#1935](https://github.com/yschimke/compose-preview-server/issues/1935)) ([70e5729](https://github.com/yschimke/compose-preview-server/commit/70e572913839eee0ae4f9c0653e6b71a122e2825))

## [3.160.0](https://github.com/yschimke/compose-preview-server/compare/v3.159.0...v3.160.0) (2026-11-14)


### Features

* add watch face complication overrides and renderer selection ([#1932](https://github.com/yschimke/compose-preview-server/issues/1932)) ([b0ea9e7](https://github.com/yschimke/compose-preview-server/commit/b0ea9e7f2ca21e0e5b4ecebc18263f916ff5ae2f))
* host immutable public component previews ([#1905](https://github.com/yschimke/compose-preview-server/issues/1905)) ([daa2ff9](https://github.com/yschimke/compose-preview-server/commit/daa2ff9b527a95e8f7eda2e9c5559ebc62a77d9d))


### Bug Fixes

* **deps:** update dependency ee.schimke.composeai:compose-ai-tools-bom to v2.90.0 ([#1921](https://github.com/yschimke/compose-preview-server/issues/1921)) ([8edbc9e](https://github.com/yschimke/compose-preview-server/commit/8edbc9e8b4a91a2eb0fc5a55345bf61e92f5ea5c))
* **deps:** update dependency ee.schimke.composeai:compose-ai-tools-bom to v2.90.1 ([#1925](https://github.com/yschimke/compose-preview-server/issues/1925)) ([32a4857](https://github.com/yschimke/compose-preview-server/commit/32a4857447ee08faf6b24a125ffffc0a127e0c60))
* **deps:** update dependency ee.schimke.composeai:compose-ai-tools-bom to v2.91.0 ([#1928](https://github.com/yschimke/compose-preview-server/issues/1928)) ([f720965](https://github.com/yschimke/compose-preview-server/commit/f72096512906dd8b2e9f5c532c3858382f0470b5))
* **deps:** update dependency ee.schimke.composeai:compose-ai-tools-bom to v2.92.0 ([#1933](https://github.com/yschimke/compose-preview-server/issues/1933)) ([275cd07](https://github.com/yschimke/compose-preview-server/commit/275cd07b1b04caf0a56e7214515823459fc75b72))
* **deps:** update dependency ee.schimke.composeai:compose-preview-contracts-bom to v3.43.0 ([#1927](https://github.com/yschimke/compose-preview-server/issues/1927)) ([0f6dcf1](https://github.com/yschimke/compose-preview-server/commit/0f6dcf138626739664ab7862caefba0c8d256b4d))
* **deps:** update dependency ee.schimke.composeai:compose-preview-daemon-bom to v3.27.4 ([#1909](https://github.com/yschimke/compose-preview-server/issues/1909)) ([e64b652](https://github.com/yschimke/compose-preview-server/commit/e64b6522530a88a22c948157c7b0fafbba1b7140))
* **deps:** update dependency ee.schimke.composeai:compose-preview-daemon-bom to v3.27.5 ([#1918](https://github.com/yschimke/compose-preview-server/issues/1918)) ([f1c71b0](https://github.com/yschimke/compose-preview-server/commit/f1c71b0909c00bf0205bb484d303158151e85ae8))
* **deps:** update dependency ee.schimke.composeai:compose-preview-daemon-bom to v3.27.7 ([#1926](https://github.com/yschimke/compose-preview-server/issues/1926)) ([d544b9a](https://github.com/yschimke/compose-preview-server/commit/d544b9a91bc96cb351ae57a2da595fed268b084b))
* **deps:** update dependency ee.schimke.composeai:livery-server to v0.10.0 ([#1922](https://github.com/yschimke/compose-preview-server/issues/1922)) ([96c61b2](https://github.com/yschimke/compose-preview-server/commit/96c61b2a2b944e9cb20a15d83977f860ca942255))
* **deps:** update dependency ee.schimke.composeai:livery-server to v0.12.0 ([#1934](https://github.com/yschimke/compose-preview-server/issues/1934)) ([a9596c6](https://github.com/yschimke/compose-preview-server/commit/a9596c6febd9b457e5a774c4d41b7786fdc42368))
* **deps:** update dependency ee.schimke.composeai:livery-server to v0.9.0 ([#1910](https://github.com/yschimke/compose-preview-server/issues/1910)) ([a002d3b](https://github.com/yschimke/compose-preview-server/commit/a002d3b6bb7346d96708adf6f062bc7632188576))
* **deps:** update dependency ee.schimke.composeai:rc-players-bom to v2.31.0 ([#1908](https://github.com/yschimke/compose-preview-server/issues/1908)) ([8ff74e4](https://github.com/yschimke/compose-preview-server/commit/8ff74e447a818203d2829782a4506c1148fa9b86))
* **deps:** update dependency ee.schimke.composeai:rc-players-bom to v2.32.0 ([#1911](https://github.com/yschimke/compose-preview-server/issues/1911)) ([7806818](https://github.com/yschimke/compose-preview-server/commit/780681887811bc0d8b946c76879151b3e5292090))
* **deps:** update dependency ee.schimke.composeai:rc-players-bom to v2.32.1 ([#1913](https://github.com/yschimke/compose-preview-server/issues/1913)) ([59b0630](https://github.com/yschimke/compose-preview-server/commit/59b0630d5deeb5217a85fe2a44cd690bc935b15e))
* **deps:** update dependency ee.schimke.composeai:rc-players-bom to v2.33.0 ([#1914](https://github.com/yschimke/compose-preview-server/issues/1914)) ([90c4d30](https://github.com/yschimke/compose-preview-server/commit/90c4d3068225b3c32d62df46121532d1b20583d7))
* **deps:** update dependency ee.schimke.composeai:remote-compose-player-js-dist to v2.33.0 ([#1923](https://github.com/yschimke/compose-preview-server/issues/1923)) ([84cd897](https://github.com/yschimke/compose-preview-server/commit/84cd8971a7074501a4de2398e81213ca1844c598))
* **deps:** update dependency org.jetbrains.kotlinx:kotlinx-serialization-json to v1.13.0 ([#1917](https://github.com/yschimke/compose-preview-server/issues/1917)) ([3a2804b](https://github.com/yschimke/compose-preview-server/commit/3a2804b94cd42beb5b4d7acc76991ff1b3837c5d))
* **deps:** update dependency org.robolectric:robolectric to v4.18 ([#1929](https://github.com/yschimke/compose-preview-server/issues/1929)) ([89da34e](https://github.com/yschimke/compose-preview-server/commit/89da34e2930585a1b2e0b457920807552008d425))
* **deps:** update rc-players to v2.30.0 ([#1906](https://github.com/yschimke/compose-preview-server/issues/1906)) ([73ef49f](https://github.com/yschimke/compose-preview-server/commit/73ef49ff26a27011b561374b492bf87f866f968e))

## [3.159.0](https://github.com/yschimke/compose-preview-server/compare/v3.158.0...v3.159.0) (2026-11-08)


### Bug Fixes

* **deps:** update dependency ee.schimke.composeai:compose-preview-ui-builder-bom to v3.130.0 ([#1903](https://github.com/yschimke/compose-preview-server/issues/1903)) ([68ac919](https://github.com/yschimke/compose-preview-server/commit/68ac919ab2471bb4cc2570f6daf87a3a9ceb130b))
* **deps:** update dependency ee.schimke.composeai:rc-players-bom to v2.28.0 ([#1902](https://github.com/yschimke/compose-preview-server/issues/1902)) ([a579076](https://github.com/yschimke/compose-preview-server/commit/a579076143ef35ca1972afbbbdeead31f1b690b4))

## [3.158.0](https://github.com/yschimke/compose-preview-server/compare/v3.157.0...v3.158.0) (2026-11-07)


### Features

* check and simulate a design's host logic ([#1900](https://github.com/yschimke/compose-preview-server/issues/1900)) ([83048b0](https://github.com/yschimke/compose-preview-server/commit/83048b021bcbdfac92faeeb6a7d78764feb1d70f))


### Bug Fixes

* **deps:** update compose-ui-builder to 3.127.0 ([#1894](https://github.com/yschimke/compose-preview-server/issues/1894)) ([1330d75](https://github.com/yschimke/compose-preview-server/commit/1330d753a478f9a46ea94d8917c4037689223e57))
* **deps:** update dependency ee.schimke.composeai:compose-ai-tools-bom to v2.88.0 ([#1896](https://github.com/yschimke/compose-preview-server/issues/1896)) ([9c76c71](https://github.com/yschimke/compose-preview-server/commit/9c76c715abcb86aae893e220e1cc4cca303caf40))
* **deps:** update dependency ee.schimke.composeai:compose-ai-tools-bom to v2.89.0 ([#1898](https://github.com/yschimke/compose-preview-server/issues/1898)) ([a0139ec](https://github.com/yschimke/compose-preview-server/commit/a0139ec54f4007f378779e9b34da56913881bff2))
* **deps:** update dependency ee.schimke.composeai:compose-preview-daemon-bom to v3.27.3 ([#1895](https://github.com/yschimke/compose-preview-server/issues/1895)) ([9d39eb6](https://github.com/yschimke/compose-preview-server/commit/9d39eb6cb781ff615f47731827fbbeae9832b95f))
* **deps:** update dependency ee.schimke.composeai:compose-preview-ui-builder-bom to v3.128.0 ([#1899](https://github.com/yschimke/compose-preview-server/issues/1899)) ([e48dd5b](https://github.com/yschimke/compose-preview-server/commit/e48dd5bda9000739def9a891cf3d28deb8c8d86c))

## [3.157.0](https://github.com/yschimke/compose-preview-server/compare/v3.156.0...v3.157.0) (2026-11-07)


### Bug Fixes

* **deps:** update dependency ee.schimke.composeai:compose-ai-tools-bom to v2.86.0 ([#1884](https://github.com/yschimke/compose-preview-server/issues/1884)) ([f2b14ea](https://github.com/yschimke/compose-preview-server/commit/f2b14eac7c26924cf921983103f14bd0164d8d07))
* **deps:** update dependency ee.schimke.composeai:compose-ai-tools-bom to v2.87.0 ([#1889](https://github.com/yschimke/compose-preview-server/issues/1889)) ([0703b26](https://github.com/yschimke/compose-preview-server/commit/0703b26ab4e8c0a523f4e982cf4d330a3c8b6ba9))
* **deps:** update dependency ee.schimke.composeai:compose-preview-contracts-bom to v3.41.0 ([#1891](https://github.com/yschimke/compose-preview-server/issues/1891)) ([792d922](https://github.com/yschimke/compose-preview-server/commit/792d9226e99e000164db0802f5f7dbaa3b50b87a))
* **deps:** update dependency ee.schimke.composeai:compose-preview-ui-builder-bom to v3.126.0 ([#1876](https://github.com/yschimke/compose-preview-server/issues/1876)) ([7d30852](https://github.com/yschimke/compose-preview-server/commit/7d30852f251cdaf00cc1347eba640e4e2ad3d188))
* **deps:** update dependency ee.schimke.composeai:rc-players-bom to v2.25.0 ([#1887](https://github.com/yschimke/compose-preview-server/issues/1887)) ([66e915b](https://github.com/yschimke/compose-preview-server/commit/66e915b22e1baca975d6e8684e0f7570d04721c1))
* **deps:** update dependency ee.schimke.composeai:rc-players-bom to v2.26.0 ([#1888](https://github.com/yschimke/compose-preview-server/issues/1888)) ([e24f1d2](https://github.com/yschimke/compose-preview-server/commit/e24f1d27f59d642fd2d18afaf770a516becce969))
* **deps:** update dependency ee.schimke.composeai:rc-players-bom to v2.27.0 ([#1892](https://github.com/yschimke/compose-preview-server/issues/1892)) ([1e448b6](https://github.com/yschimke/compose-preview-server/commit/1e448b6beb1b74d64294c7447ce533b9f903c4b6))
* **deps:** update dependency ee.schimke.composeai:remote-compose-player-js-dist to v2.26.0 ([#1890](https://github.com/yschimke/compose-preview-server/issues/1890)) ([f759ee1](https://github.com/yschimke/compose-preview-server/commit/f759ee14d50657c2d1e47dfa05423117575d877d))
* **deps:** update dependency io.github.classgraph:classgraph to v5.0.2 ([#1881](https://github.com/yschimke/compose-preview-server/issues/1881)) ([e819a61](https://github.com/yschimke/compose-preview-server/commit/e819a61e667fed641f22e3ab30c3208daafd64fb))
* **deps:** update rc-players to v2.24.0 ([#1885](https://github.com/yschimke/compose-preview-server/issues/1885)) ([cc99fc7](https://github.com/yschimke/compose-preview-server/commit/cc99fc7ad2d80c1d38aeb6b217dfcd5646769fc7))

## [3.156.0](https://github.com/yschimke/compose-preview-server/compare/v3.155.0...v3.156.0) (2026-11-05)


### Features

* **ui-builder:** title on create and rename routes over RenameDesign ([#1866](https://github.com/yschimke/compose-preview-server/issues/1866)) ([00a8e25](https://github.com/yschimke/compose-preview-server/commit/00a8e2551509f8ee58d058eb4c82c529e97522f1))


### Bug Fixes

* **deps:** update androidx-compose to v1.0.0-alpha23 ([#1871](https://github.com/yschimke/compose-preview-server/issues/1871)) ([c547dbc](https://github.com/yschimke/compose-preview-server/commit/c547dbcad3aab50ff26fc2d53a86939f40c80f33))
* **deps:** update dependency ee.schimke.composeai:compose-ai-tools-bom to v2.83.0 ([#1864](https://github.com/yschimke/compose-preview-server/issues/1864)) ([c142718](https://github.com/yschimke/compose-preview-server/commit/c142718168aaab34b1e4f4c701d40342ec9ba6db))
* **deps:** update dependency ee.schimke.composeai:compose-ai-tools-bom to v2.85.0 ([#1874](https://github.com/yschimke/compose-preview-server/issues/1874)) ([d8ea458](https://github.com/yschimke/compose-preview-server/commit/d8ea4581ba130886ae6489250d7e4da048a3d56f))
* **deps:** update dependency ee.schimke.composeai:rc-players-bom to v2.23.0 ([#1873](https://github.com/yschimke/compose-preview-server/issues/1873)) ([a64d3ef](https://github.com/yschimke/compose-preview-server/commit/a64d3ef235df39df8dc8b9008e1c247caefa744e))
* **deps:** update dependency ee.schimke.composeai:remote-compose-player-js-dist to v2.23.0 ([#1875](https://github.com/yschimke/compose-preview-server/issues/1875)) ([dc530bd](https://github.com/yschimke/compose-preview-server/commit/dc530bda7b228425536afd92cc67b03c8298211a))
* **serve:** drop the sandbox attribute from the CMP/Wasm player frame ([#1865](https://github.com/yschimke/compose-preview-server/issues/1865)) ([8bcd231](https://github.com/yschimke/compose-preview-server/commit/8bcd2313a5b3c46a9d0d48e01cd72a775bae9e82))
* **serve:** only advertise history.json when published; quiet Renovate release-asset lookups ([#1862](https://github.com/yschimke/compose-preview-server/issues/1862)) ([cd1d7e6](https://github.com/yschimke/compose-preview-server/commit/cd1d7e64325d9cf6bd678666e626b0b89b9df53e))
* **ui-builder:** leave export device previews out of design export --local on a desktop bundle ([#1869](https://github.com/yschimke/compose-preview-server/issues/1869)) ([e294982](https://github.com/yschimke/compose-preview-server/commit/e294982d888ead6cbd9d7c90e7cc547e295d64b9))
* **ui-builder:** render m3-catalog guideline frames on its CMP bundle, and say why a frame is missing ([#1868](https://github.com/yschimke/compose-preview-server/issues/1868)) ([0bc21fa](https://github.com/yschimke/compose-preview-server/commit/0bc21fa35d21bc3a0ffef0b2cdc32ce8701ced86))

## [3.155.0](https://github.com/yschimke/compose-preview-server/compare/v3.154.0...v3.155.0) (2026-11-02)


### Features

* **deploy:** serve the start guides in place at /start/ ([#1860](https://github.com/yschimke/compose-preview-server/issues/1860)) ([c1376e9](https://github.com/yschimke/compose-preview-server/commit/c1376e933d04a16b0df8753077c646e01010ab8b))


### Bug Fixes

* **deps:** update dependency ee.schimke.composeai:compose-ai-tools-bom to v2.81.0 ([#1858](https://github.com/yschimke/compose-preview-server/issues/1858)) ([b77451f](https://github.com/yschimke/compose-preview-server/commit/b77451f091d56570ad4a9ad1d7adfed8c6e639f9))
* **deps:** update dependency ee.schimke.composeai:compose-preview-daemon-bom to v3.27.2 ([#1853](https://github.com/yschimke/compose-preview-server/issues/1853)) ([e5b2ff5](https://github.com/yschimke/compose-preview-server/commit/e5b2ff5d6ae14a3f81b6ef27a5ba88df923766e5))
* keep preview zoom within a stable viewport ([#1857](https://github.com/yschimke/compose-preview-server/issues/1857)) ([c55c159](https://github.com/yschimke/compose-preview-server/commit/c55c159b8e13c2610f35c0c80c8fd9a5ce3f4e39))
* **serve-web:** count the docs at /start as docs in analytics ([#1861](https://github.com/yschimke/compose-preview-server/issues/1861)) ([4725847](https://github.com/yschimke/compose-preview-server/commit/4725847f5be85068bd8bb8780f6cb8308fea9b79))

## [3.154.0](https://github.com/yschimke/compose-preview-server/compare/v3.153.0...v3.154.0) (2026-11-01)


### Bug Fixes

* **deps:** update classgraph to 5.0.1 ([#1852](https://github.com/yschimke/compose-preview-server/issues/1852)) ([f98731e](https://github.com/yschimke/compose-preview-server/commit/f98731e639ba54cdc3080952a9f9c3aa61996ba8))
* **deps:** update dependency ee.schimke.composeai:compose-ai-tools-bom to v2.79.0 ([#1848](https://github.com/yschimke/compose-preview-server/issues/1848)) ([1de2ddd](https://github.com/yschimke/compose-preview-server/commit/1de2dddd15631f08d89f0cb7ad9d44ecdfc972c5))
* **deps:** update dependency ee.schimke.composeai:compose-preview-contracts-bom to v3.39.1 ([#1851](https://github.com/yschimke/compose-preview-server/issues/1851)) ([a9032bd](https://github.com/yschimke/compose-preview-server/commit/a9032bdaa99bbb25d6f0808c00e6fa5b7b891ef4))
* **deps:** update dependency ee.schimke.composeai:compose-preview-ui-builder-bom to v3.125.0 ([#1849](https://github.com/yschimke/compose-preview-server/issues/1849)) ([596a5e8](https://github.com/yschimke/compose-preview-server/commit/596a5e802a258ae44d72e5e62ad78d54b04411d3))
* **deps:** update dependency org.jmdns:jmdns to v3.6.5 ([#1847](https://github.com/yschimke/compose-preview-server/issues/1847)) ([ef00b10](https://github.com/yschimke/compose-preview-server/commit/ef00b106e6f028d210400b3f0bcc7c52de9fb63e))
* **deps:** update rc-players to v2.22.0 ([#1854](https://github.com/yschimke/compose-preview-server/issues/1854)) ([93393b9](https://github.com/yschimke/compose-preview-server/commit/93393b9560b493ce73ada6833945938f983ec581))

## [3.153.0](https://github.com/yschimke/compose-preview-server/compare/v3.152.0...v3.153.0) (2026-10-30)


### Bug Fixes

* **deps:** update dependency ee.schimke.composeai:compose-ai-tools-bom to v2.75.0 ([#1845](https://github.com/yschimke/compose-preview-server/issues/1845)) ([be418c5](https://github.com/yschimke/compose-preview-server/commit/be418c53c1b17267c2fe4d5734171c5d65eb5a8d))
* **deps:** update ktor to v3.6.1 ([#1841](https://github.com/yschimke/compose-preview-server/issues/1841)) ([37cf6a4](https://github.com/yschimke/compose-preview-server/commit/37cf6a40cdd0c98a72dfbd9532678fe47ccd05f9))
* **deps:** update rc-players to 2.21.0, mcp kotlin-sdk 0.16.0, node 26, daemon 3.27.0 ([#1837](https://github.com/yschimke/compose-preview-server/issues/1837)) ([4ef3a78](https://github.com/yschimke/compose-preview-server/commit/4ef3a787f953a1904ed773cf8c0859387d04c9c4))

## [3.152.0](https://github.com/yschimke/compose-preview-server/compare/v3.151.0...v3.152.0) (2026-10-29)


### Features

* **image:** optional stable operator token on a public box ([#1829](https://github.com/yschimke/compose-preview-server/issues/1829)) ([71d06ef](https://github.com/yschimke/compose-preview-server/commit/71d06ef983045c9f3db41b7357ea9218bbbb594d))

## [3.151.0](https://github.com/yschimke/compose-preview-server/compare/v3.150.0...v3.151.0) (2026-10-27)


### Features

* **auth:** GET /auth/github/whoami, so a service on the same host can reuse the sign-in ([#1822](https://github.com/yschimke/compose-preview-server/issues/1822)) ([12217c2](https://github.com/yschimke/compose-preview-server/commit/12217c24b6757955db3cd89ab8e5ecfa83d9f043))


### Bug Fixes

* **deps:** update dependency ee.schimke.composeai:compose-preview-daemon-bom to v3.26.0 ([#1795](https://github.com/yschimke/compose-preview-server/issues/1795)) ([111fb23](https://github.com/yschimke/compose-preview-server/commit/111fb23e3d00bc41b3e008a797ffc639148e43e2))
* **deps:** update rc-players to v2.19.0 ([#1826](https://github.com/yschimke/compose-preview-server/issues/1826)) ([960746e](https://github.com/yschimke/compose-preview-server/commit/960746ed77a9dde9dab5ab2c6815ca1adadd78f6))

## [3.150.0](https://github.com/yschimke/compose-preview-server/compare/v3.149.0...v3.150.0) (2026-10-24)


### Features

* **auth:** host-only GitHub sign-in with a one-time cross-host handoff ([#1817](https://github.com/yschimke/compose-preview-server/issues/1817)) ([7cbb1b0](https://github.com/yschimke/compose-preview-server/commit/7cbb1b065476fe9523cba6b6002d8a757a42233a))
* **deploy:** route the whole /__hooks/ prefix to the deploy hook ([#1814](https://github.com/yschimke/compose-preview-server/issues/1814)) ([1134613](https://github.com/yschimke/compose-preview-server/commit/1134613208d2b862f6ed3338917d3c1ee7882f84))
* **deploy:** serve extra sites from mounted Caddyfile fragments ([#1810](https://github.com/yschimke/compose-preview-server/issues/1810)) ([acb8af9](https://github.com/yschimke/compose-preview-server/commit/acb8af941c72e38fc4d52c9b5b03f2285ea6b73e))


### Bug Fixes

* **deps:** move to compose-preview-daemon 3.25.1 and daemon-compile ([#1819](https://github.com/yschimke/compose-preview-server/issues/1819)) ([00acb2b](https://github.com/yschimke/compose-preview-server/commit/00acb2b54c160ecc16a6733f1aebbcc6956e872a))
* **deps:** update dependency ee.schimke.composeai:compose-ai-tools-bom to v2.73.1 ([#1813](https://github.com/yschimke/compose-preview-server/issues/1813)) ([1e937d0](https://github.com/yschimke/compose-preview-server/commit/1e937d018641f0c7ba2ae0b2255b4b0726c3c947))
* **deps:** update dependency ee.schimke.composeai:compose-ai-tools-bom to v2.73.2 ([#1818](https://github.com/yschimke/compose-preview-server/issues/1818)) ([28f0901](https://github.com/yschimke/compose-preview-server/commit/28f09010f358208f7e7277bf7bfac0c850b88889))


### Performance Improvements

* **serve:** seed and preload the viewer's first stage frame ([#1815](https://github.com/yschimke/compose-preview-server/issues/1815)) ([10b0e7e](https://github.com/yschimke/compose-preview-server/commit/10b0e7e472424f756a3ccf4bda1c85b10188ca4b))

## [3.149.0](https://github.com/yschimke/compose-preview-server/compare/v3.148.0...v3.149.0) (2026-10-24)


### Bug Fixes

* **deploy:** route the HA design server's library sources through Caddy ([#1809](https://github.com/yschimke/compose-preview-server/issues/1809)) ([563941c](https://github.com/yschimke/compose-preview-server/commit/563941c4e1cb0bb2816636e2965bb95e652e4705))
* **deps:** update dependency ee.schimke.composeai:compose-ai-tools-bom to v2.73.0 ([#1808](https://github.com/yschimke/compose-preview-server/issues/1808)) ([bc4a223](https://github.com/yschimke/compose-preview-server/commit/bc4a223252a0677280337e7b593e9258000ea6e3))
* **deps:** update dependency ee.schimke.composeai:rc-players-bom to v2.17.5 ([#1805](https://github.com/yschimke/compose-preview-server/issues/1805)) ([30173fb](https://github.com/yschimke/compose-preview-server/commit/30173fbe2e0846e60717e4705de443bcc1a246c5))
* **deps:** update rc-players to v2.17.5 ([#1807](https://github.com/yschimke/compose-preview-server/issues/1807)) ([0ca7728](https://github.com/yschimke/compose-preview-server/commit/0ca7728d4eb5b799a57d392ff2b51e38803ba0d5))

## [3.148.0](https://github.com/yschimke/compose-preview-server/compare/v3.147.0...v3.148.0) (2026-10-23)


### Features

* **serve-web:** opt-in Wear panes view for catalog previews ([#1803](https://github.com/yschimke/compose-preview-server/issues/1803)) ([689dda3](https://github.com/yschimke/compose-preview-server/commit/689dda3a024e388ac31a1e5e24c0355d56f2f43d))


### Bug Fixes

* **deps:** adopt compose-ui-builder 3.123.0 ([#1787](https://github.com/yschimke/compose-preview-server/issues/1787)) ([7883201](https://github.com/yschimke/compose-preview-server/commit/7883201f778ddb0fbe5de99dac4b4a03fae2234b))
* **deps:** update dependency com.squareup.okhttp3:okhttp to v5.5.1 ([#1791](https://github.com/yschimke/compose-preview-server/issues/1791)) ([0627bee](https://github.com/yschimke/compose-preview-server/commit/0627bee18915cd0a07bdc5007a08656b608953a5))
* **deps:** update dependency ee.schimke.composeai:compose-ai-tools-bom to v2.71.0 ([#1796](https://github.com/yschimke/compose-preview-server/issues/1796)) ([16a9f93](https://github.com/yschimke/compose-preview-server/commit/16a9f934da33dd00c146b427bfcbd359bcbbf0b2))
* **deps:** update dependency ee.schimke.composeai:compose-ai-tools-bom to v2.72.0 ([#1802](https://github.com/yschimke/compose-preview-server/issues/1802)) ([11ccee9](https://github.com/yschimke/compose-preview-server/commit/11ccee9be564d8e3682f771543b2ffbe41f6a20a))
* **deps:** update dependency ee.schimke.composeai:compose-preview-contracts-bom to v3.38.0 ([#1794](https://github.com/yschimke/compose-preview-server/issues/1794)) ([9fff5d3](https://github.com/yschimke/compose-preview-server/commit/9fff5d3bd86a80fb6fb281e47ad162d4191fc4fe))
* **deps:** update dependency ee.schimke.composeai:compose-preview-contracts-bom to v3.39.0 ([#1799](https://github.com/yschimke/compose-preview-server/issues/1799)) ([3d57275](https://github.com/yschimke/compose-preview-server/commit/3d572756ed67ae0eb2b196e8818a76732cea600d))
* **deps:** update dependency ee.schimke.composeai:rc-player-wasm-dist to v2.17.4 ([#1800](https://github.com/yschimke/compose-preview-server/issues/1800)) ([2231961](https://github.com/yschimke/compose-preview-server/commit/2231961768cae76a27f47dfc0354c9867e276b79))
* **deps:** update dependency ee.schimke.composeai:rc-players-bom to v2.17.2 ([#1789](https://github.com/yschimke/compose-preview-server/issues/1789)) ([1a8f11a](https://github.com/yschimke/compose-preview-server/commit/1a8f11a0c6ac4bc61235c6eefa5098f24294b020))
* **deps:** update dependency ee.schimke.composeai:rc-players-bom to v2.17.4 ([#1798](https://github.com/yschimke/compose-preview-server/issues/1798)) ([2e3c4fb](https://github.com/yschimke/compose-preview-server/commit/2e3c4fbaf9818fc003e12a1491e89730add799a0))
* **deps:** update rc-players to v2.17.3 ([#1793](https://github.com/yschimke/compose-preview-server/issues/1793)) ([28be020](https://github.com/yschimke/compose-preview-server/commit/28be020cc61569486d77b44e26e20819b114e859))

## [3.147.0](https://github.com/yschimke/compose-preview-server/compare/v3.146.0...v3.147.0) (2026-10-21)


### Bug Fixes

* **deploy:** fail a rollout loudly when the compose project does not load ([#1770](https://github.com/yschimke/compose-preview-server/issues/1770)) ([37a5be4](https://github.com/yschimke/compose-preview-server/commit/37a5be4e26dfc125b1253915f4d9080781743b32))
* **deps:** update androidx-compose to v1.0.0-alpha22 ([#1785](https://github.com/yschimke/compose-preview-server/issues/1785)) ([bd05919](https://github.com/yschimke/compose-preview-server/commit/bd059192034eca85515a003db350fa705d10172f))
* **deps:** update dependency ee.schimke.composeai:compose-ai-tools-bom to v2.70.2 ([#1773](https://github.com/yschimke/compose-preview-server/issues/1773)) ([4ceba7f](https://github.com/yschimke/compose-preview-server/commit/4ceba7f95348ad4bf0c6767df3b3194c198d1c5a))
* **deps:** update dependency ee.schimke.composeai:compose-ai-tools-bom to v2.70.5 ([#1778](https://github.com/yschimke/compose-preview-server/issues/1778)) ([c8fb292](https://github.com/yschimke/compose-preview-server/commit/c8fb292e7c58d27ec3809e8051cafac1745ff449))
* **deps:** update dependency ee.schimke.composeai:compose-ai-tools-bom to v2.70.7 ([#1782](https://github.com/yschimke/compose-preview-server/issues/1782)) ([cf04857](https://github.com/yschimke/compose-preview-server/commit/cf04857fa5cc040573aa2882aff3174b8e65792f))
* **deps:** update dependency ee.schimke.composeai:compose-preview-daemon-bom to v3.21.0 ([#1769](https://github.com/yschimke/compose-preview-server/issues/1769)) ([64ce359](https://github.com/yschimke/compose-preview-server/commit/64ce359ecf551336386e5008ff70968d407c8c50))
* **deps:** update dependency ee.schimke.composeai:compose-preview-daemon-bom to v3.21.1 ([#1772](https://github.com/yschimke/compose-preview-server/issues/1772)) ([464d553](https://github.com/yschimke/compose-preview-server/commit/464d553d5535eaa50974780521c1f2d6531b9beb))
* **deps:** update dependency ee.schimke.composeai:compose-preview-daemon-bom to v3.21.3 ([#1777](https://github.com/yschimke/compose-preview-server/issues/1777)) ([62f9308](https://github.com/yschimke/compose-preview-server/commit/62f930825859dc369ff517d4410ccf0f6e47fe26))
* **deps:** update dependency ee.schimke.composeai:compose-preview-daemon-bom to v3.21.4 ([#1781](https://github.com/yschimke/compose-preview-server/issues/1781)) ([8bed9c8](https://github.com/yschimke/compose-preview-server/commit/8bed9c81d37fa64b50b365e927bfbe567470e974))
* **deps:** update dependency ee.schimke.composeai:rc-players-bom to v2.17.1 ([#1786](https://github.com/yschimke/compose-preview-server/issues/1786)) ([bb85887](https://github.com/yschimke/compose-preview-server/commit/bb85887d86fbe792e4c88f8f15b9a6b55b5d0706))
* **deps:** update rc-players to v2.17.0 ([#1774](https://github.com/yschimke/compose-preview-server/issues/1774)) ([fa63169](https://github.com/yschimke/compose-preview-server/commit/fa6316918f2f0d3f48c33d1bdd235779e280b6a9))

## [3.146.0](https://github.com/yschimke/compose-preview-server/compare/v3.145.0...v3.146.0) (2026-10-19)


### Bug Fixes

* **deps:** bump composeai-tools to 2.69.2 for the bundle daemon R-class union ([#1761](https://github.com/yschimke/compose-preview-server/issues/1761)) ([564653f](https://github.com/yschimke/compose-preview-server/commit/564653f572691044d99d935e1cbb1873d641781a))
* **deps:** update dependency ee.schimke.composeai:compose-ai-tools-bom to v2.68.6 ([#1753](https://github.com/yschimke/compose-preview-server/issues/1753)) ([5e1c898](https://github.com/yschimke/compose-preview-server/commit/5e1c89828788af3e715b525e79a0873aa8104c22))
* **deps:** update dependency ee.schimke.composeai:compose-ai-tools-bom to v2.69.2 ([#1763](https://github.com/yschimke/compose-preview-server/issues/1763)) ([4691d20](https://github.com/yschimke/compose-preview-server/commit/4691d208b992432e20741999a3c53c59c294b29c))
* **deps:** update dependency ee.schimke.composeai:compose-preview-contracts-bom to v3.37.0 ([#1764](https://github.com/yschimke/compose-preview-server/issues/1764)) ([59e341f](https://github.com/yschimke/compose-preview-server/commit/59e341feafa2a96055eaf76ea909d00160c159af))
* **deps:** update dependency ee.schimke.composeai:compose-preview-daemon-bom to v3.18.9 ([#1759](https://github.com/yschimke/compose-preview-server/issues/1759)) ([1d912d6](https://github.com/yschimke/compose-preview-server/commit/1d912d6037f8fa4445f30904b49ad56759b5b689))
* **deps:** update dependency ee.schimke.composeai:compose-preview-daemon-bom to v3.20.0 ([#1765](https://github.com/yschimke/compose-preview-server/issues/1765)) ([1faa907](https://github.com/yschimke/compose-preview-server/commit/1faa9075cb8bafaf58cc2392121e35e54297e75e))
* **deps:** update dependency ee.schimke.composeai:compose-preview-daemon-bom to v3.20.1 ([#1766](https://github.com/yschimke/compose-preview-server/issues/1766)) ([748ba78](https://github.com/yschimke/compose-preview-server/commit/748ba78771b348d444bbb6b9d99610b34cb133df))
* **deps:** update dependency ee.schimke.composeai:compose-preview-ui-builder-bom to v3.122.0 ([#1756](https://github.com/yschimke/compose-preview-server/issues/1756)) ([aba52e0](https://github.com/yschimke/compose-preview-server/commit/aba52e057a34ea31c496e3845217abd68a63006a))
* **deps:** update dependency org.jetbrains.kotlinx:kotlinx-serialization-json to v1.12.0 ([#1767](https://github.com/yschimke/compose-preview-server/issues/1767)) ([635ddbf](https://github.com/yschimke/compose-preview-server/commit/635ddbfda4dd2d219be757498c712cc055826763))
* **deps:** update rc-players to v2.16.1 ([#1755](https://github.com/yschimke/compose-preview-server/issues/1755)) ([270bab3](https://github.com/yschimke/compose-preview-server/commit/270bab3dffadd902a53e9e9a492bfa795c12aeef))
* reject incompatible build-host handshake responses ([#1758](https://github.com/yschimke/compose-preview-server/issues/1758)) ([07e2038](https://github.com/yschimke/compose-preview-server/commit/07e2038cc323aaaa180b25dfa03644b70179f561))

## [3.145.0](https://github.com/yschimke/compose-preview-server/compare/v3.144.0...v3.145.0) (2026-10-18)


### Bug Fixes

* **deps:** retain supported Java runtime lanes ([#1744](https://github.com/yschimke/compose-preview-server/issues/1744)) ([aea8c5a](https://github.com/yschimke/compose-preview-server/commit/aea8c5a9d73c6758af8783c540965b14f6f9e142))
* **deps:** update dependency ee.schimke.composeai:compose-ai-tools-bom to v2.68.5 ([#1751](https://github.com/yschimke/compose-preview-server/issues/1751)) ([6425d11](https://github.com/yschimke/compose-preview-server/commit/6425d1111622a38419c3ab283cdf2ed873b31109))
* **deps:** update dependency ee.schimke.composeai:compose-preview-daemon-bom to v3.18.8 ([#1752](https://github.com/yschimke/compose-preview-server/issues/1752)) ([85f6e4f](https://github.com/yschimke/compose-preview-server/commit/85f6e4f98e909f57aab1aa8ecfea60819bab066e))
* **deps:** update rc-players to v2.16.0 ([#1750](https://github.com/yschimke/compose-preview-server/issues/1750)) ([6d07f2f](https://github.com/yschimke/compose-preview-server/commit/6d07f2fce68ed65894121e482a0f3502c07a78cf))
* **server:** return retryable overload for concurrent exports ([#1748](https://github.com/yschimke/compose-preview-server/issues/1748)) ([df9b549](https://github.com/yschimke/compose-preview-server/commit/df9b549c645a7a4154fff7744e4b9ce8a05616e6))
* **ui-builder:** preserve root offline creation and stage config cleanup ([#1745](https://github.com/yschimke/compose-preview-server/issues/1745)) ([ca0a47f](https://github.com/yschimke/compose-preview-server/commit/ca0a47fc95d2cd0ffb3306fa039230340a3ebe07))

## [3.144.0](https://github.com/yschimke/compose-preview-server/compare/v3.143.0...v3.144.0) (2026-10-18)


### Bug Fixes

* **deps:** update dependency ee.schimke.composeai:compose-preview-daemon-bom to v3.18.7 ([#1736](https://github.com/yschimke/compose-preview-server/issues/1736)) ([433a36b](https://github.com/yschimke/compose-preview-server/commit/433a36b8852b267f52187402efe317389e9c6ed4))
* **deps:** update dependency ee.schimke.composeai:compose-preview-ui-builder-bom to v3.121.0 ([#1737](https://github.com/yschimke/compose-preview-server/issues/1737)) ([54d7bf5](https://github.com/yschimke/compose-preview-server/commit/54d7bf5dfed753f1d41a791b7ee2981cb8ae92b4))
* **renovate:** keep ClassGraph below Java 25-only v6 ([#1743](https://github.com/yschimke/compose-preview-server/issues/1743)) ([a14cc85](https://github.com/yschimke/compose-preview-server/commit/a14cc85f0feb329c5938661fc1e861cc2b477180))

## [3.143.0](https://github.com/yschimke/compose-preview-server/compare/v3.142.0...v3.143.0) (2026-10-17)


### Features

* **deploy:** add independent deployment and stage site extraction ([#1729](https://github.com/yschimke/compose-preview-server/issues/1729)) ([76392ca](https://github.com/yschimke/compose-preview-server/commit/76392ca38a79314e0be4576f5133eb9d6ebb14f0))
* **deploy:** route optional read-only Home Assistant demo ([#1724](https://github.com/yschimke/compose-preview-server/issues/1724)) ([3c77022](https://github.com/yschimke/compose-preview-server/commit/3c77022f6beb5d7ad707bea9c5652d7437ad7ecc))
* **deploy:** route the public WASM dashboard demo ([#1725](https://github.com/yschimke/compose-preview-server/issues/1725)) ([085e3a9](https://github.com/yschimke/compose-preview-server/commit/085e3a98e342e1b7ccfd456f2d422874d8520ffa))


### Bug Fixes

* **catalogs:** register declaration-only builder catalogs ([#1733](https://github.com/yschimke/compose-preview-server/issues/1733)) ([7d60f3d](https://github.com/yschimke/compose-preview-server/commit/7d60f3d16e1d1bff3630978e6a6e4c548316a881))
* **deps:** update dependency ee.schimke.composeai:compose-ai-tools-bom to v2.68.2 ([#1731](https://github.com/yschimke/compose-preview-server/issues/1731)) ([1ad11a4](https://github.com/yschimke/compose-preview-server/commit/1ad11a480659725b2678de7658f1a423f3000d99))
* **deps:** update dependency ee.schimke.composeai:compose-preview-contracts-bom to v3.36.0 ([#1735](https://github.com/yschimke/compose-preview-server/issues/1735)) ([915c348](https://github.com/yschimke/compose-preview-server/commit/915c348a5b939e60a0a7438f8b3e76492a4d5690))
* **deps:** update dependency ee.schimke.composeai:compose-preview-daemon-bom to v3.18.6 ([#1730](https://github.com/yschimke/compose-preview-server/issues/1730)) ([d377a8a](https://github.com/yschimke/compose-preview-server/commit/d377a8a574e4ab21b1c364b070fcaa701ee2d282))
* **deps:** update dependency ee.schimke.composeai:compose-preview-ui-builder-bom to v3.120.0 ([#1721](https://github.com/yschimke/compose-preview-server/issues/1721)) ([acf754a](https://github.com/yschimke/compose-preview-server/commit/acf754a97dc47ab3f4d2ea06edea1ebc3f6995aa))
* **deps:** update rc-players to v2.14.0 ([#1732](https://github.com/yschimke/compose-preview-server/issues/1732)) ([819c3f4](https://github.com/yschimke/compose-preview-server/commit/819c3f48b1e5370bb7f7e59fc799184d00a7a52c))
* **deps:** update rc-players to v2.15.0 ([#1734](https://github.com/yschimke/compose-preview-server/issues/1734)) ([b978394](https://github.com/yschimke/compose-preview-server/commit/b9783943182b672f14b8bc2c06190bd22a8fa26c))
* **lovelace:** allow dashboard catalog on the HA editor host ([#1728](https://github.com/yschimke/compose-preview-server/issues/1728)) ([b748b52](https://github.com/yschimke/compose-preview-server/commit/b748b52a47ea807a905d8f4e0b051a04bf329b11))

## [3.142.0](https://github.com/yschimke/compose-preview-server/compare/v3.141.0...v3.142.0) (2026-10-17)


### ⚠ BREAKING CHANGES

* **ui-builder:** retire catalog ownership switches ([#1716](https://github.com/yschimke/compose-preview-server/issues/1716))

### Features

* let an agent grant carry ui-builder-destructive into the design service ([#1701](https://github.com/yschimke/compose-preview-server/issues/1701)) ([4c8add2](https://github.com/yschimke/compose-preview-server/commit/4c8add2c6db11976ed9ba4b4becc53f462ca9db0))
* **lovelace:** serve the dashboard JSON export lane and catalog ([#1708](https://github.com/yschimke/compose-preview-server/issues/1708)) ([2f39b18](https://github.com/yschimke/compose-preview-server/commit/2f39b185f5c4d878a39fd8d321d8de38e801a4d4))


### Bug Fixes

* **deps:** update compose-multiplatform to v1.12.2 ([#1695](https://github.com/yschimke/compose-preview-server/issues/1695)) ([31a0462](https://github.com/yschimke/compose-preview-server/commit/31a046216995e8341b5b2959586a6d79a01cc1ea))
* **deps:** update dependency ee.schimke.composeai:compose-ai-tools-bom to v2.61.0 ([#1696](https://github.com/yschimke/compose-preview-server/issues/1696)) ([e31431a](https://github.com/yschimke/compose-preview-server/commit/e31431a4489ff9eade4a5021fb65a4f416425fd3))
* **deps:** update dependency ee.schimke.composeai:compose-ai-tools-bom to v2.61.2 ([#1700](https://github.com/yschimke/compose-preview-server/issues/1700)) ([1f96e7c](https://github.com/yschimke/compose-preview-server/commit/1f96e7ce8035769a785283f46bce8c337c7203cf))
* **deps:** update dependency ee.schimke.composeai:compose-ai-tools-bom to v2.62.0 ([#1702](https://github.com/yschimke/compose-preview-server/issues/1702)) ([58d742e](https://github.com/yschimke/compose-preview-server/commit/58d742e57694f9665d67e843601e6a925173a220))
* **deps:** update dependency ee.schimke.composeai:compose-ai-tools-bom to v2.63.0 ([#1704](https://github.com/yschimke/compose-preview-server/issues/1704)) ([346a6d0](https://github.com/yschimke/compose-preview-server/commit/346a6d0a422dff7e726611526071f9ebd712799f))
* **deps:** update dependency ee.schimke.composeai:compose-ai-tools-bom to v2.64.2 ([#1707](https://github.com/yschimke/compose-preview-server/issues/1707)) ([3fb8128](https://github.com/yschimke/compose-preview-server/commit/3fb8128de54bd754b59d00a6fb7f4badb24ab6d0))
* **deps:** update dependency ee.schimke.composeai:compose-ai-tools-bom to v2.64.3 ([#1709](https://github.com/yschimke/compose-preview-server/issues/1709)) ([1e29af2](https://github.com/yschimke/compose-preview-server/commit/1e29af23b8dcd9b96c8912e86f4c8fdf7223d1e2))
* **deps:** update dependency ee.schimke.composeai:compose-ai-tools-bom to v2.64.4 ([#1713](https://github.com/yschimke/compose-preview-server/issues/1713)) ([e2ef41e](https://github.com/yschimke/compose-preview-server/commit/e2ef41e5e423ed9f175a1c15af75591e2395efba))
* **deps:** update dependency ee.schimke.composeai:compose-ai-tools-bom to v2.64.5 ([#1715](https://github.com/yschimke/compose-preview-server/issues/1715)) ([2696480](https://github.com/yschimke/compose-preview-server/commit/26964800073582b63d59f70bd0abfca838620c92))
* **deps:** update dependency ee.schimke.composeai:compose-ai-tools-bom to v2.66.0 ([#1718](https://github.com/yschimke/compose-preview-server/issues/1718)) ([3382335](https://github.com/yschimke/compose-preview-server/commit/33823352001ab0b06456c187606851ffcc88ef1b))
* **deps:** update dependency ee.schimke.composeai:compose-ai-tools-bom to v2.67.0 ([#1720](https://github.com/yschimke/compose-preview-server/issues/1720)) ([e9b479f](https://github.com/yschimke/compose-preview-server/commit/e9b479f680a3d6eabd4cc5a67f57956bf964ff63))
* **deps:** update dependency ee.schimke.composeai:compose-preview-contracts-bom to v3.35.0 ([#1703](https://github.com/yschimke/compose-preview-server/issues/1703)) ([0b1f144](https://github.com/yschimke/compose-preview-server/commit/0b1f144d236ac9f40f7cd71a5cdb81d5ebdf0059))
* **deps:** update dependency ee.schimke.composeai:compose-preview-daemon-bom to v3.17.1 ([#1699](https://github.com/yschimke/compose-preview-server/issues/1699)) ([7a3ae6f](https://github.com/yschimke/compose-preview-server/commit/7a3ae6f8351487e1f72f9d763d280afa3f31d136))
* **deps:** update dependency ee.schimke.composeai:compose-preview-daemon-bom to v3.18.0 ([#1705](https://github.com/yschimke/compose-preview-server/issues/1705)) ([2a86b7b](https://github.com/yschimke/compose-preview-server/commit/2a86b7baf03c5b6215eb807b85b016770d924a52))
* **deps:** update dependency ee.schimke.composeai:compose-preview-daemon-bom to v3.18.1 ([#1706](https://github.com/yschimke/compose-preview-server/issues/1706)) ([4548c97](https://github.com/yschimke/compose-preview-server/commit/4548c97867666c659be686603c2379d144aee6f3))
* **deps:** update dependency ee.schimke.composeai:compose-preview-daemon-bom to v3.18.2 ([#1710](https://github.com/yschimke/compose-preview-server/issues/1710)) ([9bb8c5e](https://github.com/yschimke/compose-preview-server/commit/9bb8c5ecb9e463f784937439be3ac3cd2722c81e))
* **deps:** update dependency ee.schimke.composeai:compose-preview-daemon-bom to v3.18.3 ([#1712](https://github.com/yschimke/compose-preview-server/issues/1712)) ([f3d6e79](https://github.com/yschimke/compose-preview-server/commit/f3d6e79fb95d5386fa1c499830465ddb355f43fb))
* **deps:** update dependency ee.schimke.composeai:compose-preview-daemon-bom to v3.18.4 ([#1714](https://github.com/yschimke/compose-preview-server/issues/1714)) ([5a97c86](https://github.com/yschimke/compose-preview-server/commit/5a97c86d4cbb8c9e8d62ff1134a9679e31ae7e1d))
* **deps:** update dependency ee.schimke.composeai:compose-preview-ui-builder-bom to v3.118.0 ([#1692](https://github.com/yschimke/compose-preview-server/issues/1692)) ([9185e59](https://github.com/yschimke/compose-preview-server/commit/9185e5988a0d3dbf95ad24a160a6fe5dbf10674a))
* **deps:** update dependency ee.schimke.composeai:compose-preview-ui-builder-bom to v3.119.0 ([#1719](https://github.com/yschimke/compose-preview-server/issues/1719)) ([f8b8324](https://github.com/yschimke/compose-preview-server/commit/f8b8324a440da18e97872c49dd73e19f2d98c686))
* **deps:** update dependency ee.schimke.composeai:rc-players-bom to v2.13.1 ([#1717](https://github.com/yschimke/compose-preview-server/issues/1717)) ([79e4018](https://github.com/yschimke/compose-preview-server/commit/79e4018fb07fdeda6447ecece91e34682420d2c2))
* **deps:** update rc-players to v2.13.0 ([#1711](https://github.com/yschimke/compose-preview-server/issues/1711)) ([ee80c4e](https://github.com/yschimke/compose-preview-server/commit/ee80c4ee9e52d8ecb2e2eb67fb9d6b1c462fd373))
* **ui-builder:** accept legacy ownership fields during rollout ([#1722](https://github.com/yschimke/compose-preview-server/issues/1722)) ([b6cfb65](https://github.com/yschimke/compose-preview-server/commit/b6cfb65de550cada8426e1ee41764c878b2238b4))


### Code Refactoring

* **ui-builder:** retire catalog ownership switches ([#1716](https://github.com/yschimke/compose-preview-server/issues/1716)) ([c0bd7eb](https://github.com/yschimke/compose-preview-server/commit/c0bd7eba491b430fdfd454ae88164c115a5a7c7e))

## [3.141.0](https://github.com/yschimke/compose-preview-server/compare/v3.140.0...v3.141.0) (2026-10-15)


### Features

* open every local module on one page and follow edits there ([#1694](https://github.com/yschimke/compose-preview-server/issues/1694)) ([da2991a](https://github.com/yschimke/compose-preview-server/commit/da2991a899abab06ad80cdd1a1f04684923f4988))
* **ui-builder:** report node bounds for Wear widgets on the CMP player ([#1688](https://github.com/yschimke/compose-preview-server/issues/1688)) ([fbe1b8e](https://github.com/yschimke/compose-preview-server/commit/fbe1b8ee4ca66aef19d1033f067fd22642d24f1a))


### Bug Fixes

* **deps:** update dependency ee.schimke.composeai:compose-preview-daemon-bom to v3.17.0 ([#1697](https://github.com/yschimke/compose-preview-server/issues/1697)) ([e51d81e](https://github.com/yschimke/compose-preview-server/commit/e51d81e382ea78e9438116780d8b4cc382acb71e))

## [3.140.0](https://github.com/yschimke/compose-preview-server/compare/v3.139.0...v3.140.0) (2026-10-15)


### Features

* **catalogs:** offer a published catalog's declared themes, applied to replayed documents ([#1689](https://github.com/yschimke/compose-preview-server/issues/1689)) ([f757584](https://github.com/yschimke/compose-preview-server/commit/f7575846aa57446cce548479d9b59733469d72d8))
* **deploy:** offer only ha-cards in the Home Assistant card designer, catalog under ha.coo.ee ([#1669](https://github.com/yschimke/compose-preview-server/issues/1669)) ([d760df0](https://github.com/yschimke/compose-preview-server/commit/d760df0a6b3cd38ec5e5d1ba800d0167f7a10f5b))
* **deploy:** serve ha.coo.ee from the committed edge, split between the HA design server and the preview server ([#1680](https://github.com/yschimke/compose-preview-server/issues/1680)) ([218d7ea](https://github.com/yschimke/compose-preview-server/commit/218d7ea0d23c6097f9809c055921ffb9205fac05))
* rebuild a local module after an edit without restarting ([#1682](https://github.com/yschimke/compose-preview-server/issues/1682)) ([0d29cf7](https://github.com/yschimke/compose-preview-server/commit/0d29cf78427c6d5076593538e6924ca7ede7ff52))
* rebuild a local module when its sources change and refresh open pages ([#1684](https://github.com/yschimke/compose-preview-server/issues/1684)) ([4296f80](https://github.com/yschimke/compose-preview-server/commit/4296f8075333d26d0062ab23e4b1a3629fe7b621))
* **serve:** /start on the catalog host redirects to a CLI guide ([#1665](https://github.com/yschimke/compose-preview-server/issues/1665)) ([3477732](https://github.com/yschimke/compose-preview-server/commit/3477732d1305a37d51a27f1a56e0fc2b1424a60d))
* show every local module's previews on one page ([#1690](https://github.com/yschimke/compose-preview-server/issues/1690)) ([ece0909](https://github.com/yschimke/compose-preview-server/commit/ece09092b1689e95a2b68e4f1ef97aff93eb14b0))
* **ui-builder:** A/B export report for the typed pilots ([#1673](https://github.com/yschimke/compose-preview-server/issues/1673)) ([71cc11e](https://github.com/yschimke/compose-preview-server/commit/71cc11eb95453e5a824b2a0a7542c45a3251d273))
* **ui-builder:** group the A/B report's refusal reasons ([#1676](https://github.com/yschimke/compose-preview-server/issues/1676)) ([646bd16](https://github.com/yschimke/compose-preview-server/commit/646bd16900f1e3f50d2607fb65c2216bb13ff72b))
* **ui-builder:** report native compile failures, draw widgets in their hosts, surface home and canonical origin ([#1668](https://github.com/yschimke/compose-preview-server/issues/1668)) ([7fb76f6](https://github.com/yschimke/compose-preview-server/commit/7fb76f66cdc3c08ed72fa15f95d898911bd4bc90))
* **ui-builder:** serve live catalog capabilities for MCP apps ([#1675](https://github.com/yschimke/compose-preview-server/issues/1675)) ([1a7885c](https://github.com/yschimke/compose-preview-server/commit/1a7885c75386588d5575f2ebdb27a3b62c1ec896))


### Bug Fixes

* **deploy:** hold cli.startUrl back until the box runs a release that knows it ([#1678](https://github.com/yschimke/compose-preview-server/issues/1678)) ([07b8276](https://github.com/yschimke/compose-preview-server/commit/07b8276e16e9a71c04dbfb66a6a125a68937a3d2))
* **deps:** bump compose-ai-tools to 2.60.0 and fix the cmp-jvm live test flake ([#1683](https://github.com/yschimke/compose-preview-server/issues/1683)) ([c5b4a71](https://github.com/yschimke/compose-preview-server/commit/c5b4a7161957ec23f06d388cdc60fec6adc8b18e))
* **deps:** update dependency ee.schimke.composeai:compose-preview-contracts-bom to v3.32.0 ([#1672](https://github.com/yschimke/compose-preview-server/issues/1672)) ([da46176](https://github.com/yschimke/compose-preview-server/commit/da4617699e1e3c89f49836997e86af22ad3226e4))
* **deps:** update dependency ee.schimke.composeai:compose-preview-contracts-bom to v3.33.0 ([#1691](https://github.com/yschimke/compose-preview-server/issues/1691)) ([4a53e17](https://github.com/yschimke/compose-preview-server/commit/4a53e17e7fcda5471f4914278b4b56db044956ac))
* **deps:** update dependency ee.schimke.composeai:compose-preview-daemon-bom to v3.16.2 ([#1662](https://github.com/yschimke/compose-preview-server/issues/1662)) ([bf39067](https://github.com/yschimke/compose-preview-server/commit/bf39067bbbd1cd7f8a01bd3d30919384b806322d))
* **deps:** update dependency ee.schimke.composeai:compose-preview-ui-builder-bom to v3.113.0 ([#1663](https://github.com/yschimke/compose-preview-server/issues/1663)) ([a3ffade](https://github.com/yschimke/compose-preview-server/commit/a3ffade6f600a1099fad5499103a48d3124087f7))
* **ui-builder:** export catalogs publishing typed projections through them ([#1679](https://github.com/yschimke/compose-preview-server/issues/1679)) ([ea3f241](https://github.com/yschimke/compose-preview-server/commit/ea3f2419f29691ad0975bf36eb44f1a8dd59b54f))
* **ui-builder:** report the export's own diagnostics on ui_builder_export ([#1670](https://github.com/yschimke/compose-preview-server/issues/1670)) ([10a6933](https://github.com/yschimke/compose-preview-server/commit/10a6933143521e2ef67f1f00a145f0fb37bfba88))

## [3.139.0](https://github.com/yschimke/compose-preview-server/compare/v3.138.0...v3.139.0) (2026-10-14)


### Features

* **deploy:** serve the typed pilots on preview.coo.ee, unlisted ([#1661](https://github.com/yschimke/compose-preview-server/issues/1661)) ([8f3a940](https://github.com/yschimke/compose-preview-server/commit/8f3a940523a29a4919a13c81e009d6d16658fe6b))
* **serve:** serve UI-builder catalogs unlisted for pilots ([#1654](https://github.com/yschimke/compose-preview-server/issues/1654)) ([1f8f18f](https://github.com/yschimke/compose-preview-server/commit/1f8f18f23f530bf99b456ba2e7bd0b07ca2dd3e9))
* **ui-builder:** serve MeshCore's published typed catalog from its output repository ([#1647](https://github.com/yschimke/compose-preview-server/issues/1647)) ([674a3a7](https://github.com/yschimke/compose-preview-server/commit/674a3a753620a93dc43f38b337c029c685acf65d))


### Bug Fixes

* **deps:** update dependency ee.schimke.composeai:compose-preview-contracts-bom to v3.31.0 ([#1659](https://github.com/yschimke/compose-preview-server/issues/1659)) ([201c084](https://github.com/yschimke/compose-preview-server/commit/201c0843ba9ea9ac0de19bb83e654b8007cfdf53))
* **serve:** let pages load the analytics tracker from its configured origin ([#1655](https://github.com/yschimke/compose-preview-server/issues/1655)) ([9115dba](https://github.com/yschimke/compose-preview-server/commit/9115dba37ad5917656ca5212419c17b8c8810486))
* **serve:** withhold an unusable unowned catalog instead of failing the builder ([#1660](https://github.com/yschimke/compose-preview-server/issues/1660)) ([041b8bb](https://github.com/yschimke/compose-preview-server/commit/041b8bb35ddec5c1b1506ae565fb1f6f3c797ec2))

## [3.138.0](https://github.com/yschimke/compose-preview-server/compare/v3.137.0...v3.138.0) (2026-10-13)


### Bug Fixes

* **deps:** move the UI builder to 3.112.0 so a white-labelled host asks signed-out visitors to sign in ([#1653](https://github.com/yschimke/compose-preview-server/issues/1653)) ([ae74b4e](https://github.com/yschimke/compose-preview-server/commit/ae74b4ee23349a892aaae134796f2bfd92a9d545))
* **deps:** update dependency ee.schimke.composeai:compose-ai-tools-bom to v2.57.0 ([#1651](https://github.com/yschimke/compose-preview-server/issues/1651)) ([7493775](https://github.com/yschimke/compose-preview-server/commit/74937758537c6df4b51de3a3919bd14bb1fcca30))
* **deps:** update dependency ee.schimke.composeai:compose-preview-daemon-bom to v3.16.1 ([#1650](https://github.com/yschimke/compose-preview-server/issues/1650)) ([663329c](https://github.com/yschimke/compose-preview-server/commit/663329c9ebb660e6a215a67a9f461585bd4a4057))
* **serve-web:** allow a 100 kB viewer bundle ([#1649](https://github.com/yschimke/compose-preview-server/issues/1649)) ([861394f](https://github.com/yschimke/compose-preview-server/commit/861394fc84863004eb8561c32fe2f9fa2a1e5f59))

## [3.137.0](https://github.com/yschimke/compose-preview-server/compare/v3.136.0...v3.137.0) (2026-10-13)


### Features

* **ui-builder:** serve Home Assistant typed catalog from output repo ([#1642](https://github.com/yschimke/compose-preview-server/issues/1642)) ([47904e0](https://github.com/yschimke/compose-preview-server/commit/47904e022ca0056bba64090685f2cbe385f62ff1))

## [3.136.0](https://github.com/yschimke/compose-preview-server/compare/v3.135.0...v3.136.0) (2026-10-13)


### Bug Fixes

* **serve:** withhold a catalog the builder cannot define instead of failing the builder ([#1641](https://github.com/yschimke/compose-preview-server/issues/1641)) ([db77284](https://github.com/yschimke/compose-preview-server/commit/db77284b9428b16e26cdbefa6c07b63fedfa0bba))

## [3.135.0](https://github.com/yschimke/compose-preview-server/compare/v3.134.0...v3.135.0) (2026-10-13)


### Features

* **deploy:** trust the MeshCore and Home Assistant -out repositories' delivery branches ([#1634](https://github.com/yschimke/compose-preview-server/issues/1634)) ([8f73c32](https://github.com/yschimke/compose-preview-server/commit/8f73c32e9f52744487cf63c96f637646f8b53f19))
* **ui-builder:** seed import from a listed origin, and a white-labelled builder profile per host ([#1632](https://github.com/yschimke/compose-preview-server/issues/1632)) ([eb97021](https://github.com/yschimke/compose-preview-server/commit/eb97021751e34bb4dea865f01d14d93f60586591))


### Bug Fixes

* **deps:** update dependency ee.schimke.composeai:compose-ai-tools-bom to v2.55.0 ([#1633](https://github.com/yschimke/compose-preview-server/issues/1633)) ([a4b8ea3](https://github.com/yschimke/compose-preview-server/commit/a4b8ea34a4edb8c9634f2acc952d407198aa04c7))
* **deps:** update dependency ee.schimke.composeai:compose-preview-ui-builder-bom to v3.110.0 ([#1635](https://github.com/yschimke/compose-preview-server/issues/1635)) ([5432591](https://github.com/yschimke/compose-preview-server/commit/54325915787ddb1661803e764cce130adb089a29))
* **deps:** update dependency io.github.classgraph:classgraph to v4.8.199 ([#1639](https://github.com/yschimke/compose-preview-server/issues/1639)) ([b9c23ae](https://github.com/yschimke/compose-preview-server/commit/b9c23aea1231ddd3db2a3a3875073fb2231ba818))
* **deps:** update rc-players ([#1630](https://github.com/yschimke/compose-preview-server/issues/1630)) ([125def6](https://github.com/yschimke/compose-preview-server/commit/125def6a751edbaa572b1acb48741dbac8e513b9))

## [3.134.0](https://github.com/yschimke/compose-preview-server/compare/v3.133.0...v3.134.0) (2026-10-12)


### Features

* **serve:** offer the swift-appkit player and route it to rc-swift-render ([#1619](https://github.com/yschimke/compose-preview-server/issues/1619)) ([4c41267](https://github.com/yschimke/compose-preview-server/commit/4c412672880cbe9e267e175e53ce0fe2de3a24a9))


### Bug Fixes

* **deps:** move rc-players to 2.11.0 so CMP gauges bound to their canvas size draw ([#1627](https://github.com/yschimke/compose-preview-server/issues/1627)) ([a35b463](https://github.com/yschimke/compose-preview-server/commit/a35b463d837bcdf80c6c851f633f647191cdcd2a))
* **deps:** update dependency io.github.classgraph:classgraph to v4.8.198 ([#1629](https://github.com/yschimke/compose-preview-server/issues/1629)) ([462f6d1](https://github.com/yschimke/compose-preview-server/commit/462f6d1d6ac5daa338c225987bc3cb38e0e52995))

## [3.133.0](https://github.com/yschimke/compose-preview-server/compare/v3.132.0...v3.133.0) (2026-10-12)


### Bug Fixes

* **deps:** update dependency ee.schimke.composeai:compose-ai-tools-bom to v2.54.0 ([#1623](https://github.com/yschimke/compose-preview-server/issues/1623)) ([a6c6ffb](https://github.com/yschimke/compose-preview-server/commit/a6c6ffb7687c8b932114fffecbecd1d6b86ed690))
* **mcp-app:** show the whole render in Actual size ([#1620](https://github.com/yschimke/compose-preview-server/issues/1620)) ([d169f9a](https://github.com/yschimke/compose-preview-server/commit/d169f9a0bee0ec2223f53a7abb19845b17b26e9b))
* **serve:** give a carried document's held session a foreground live seat ([#1625](https://github.com/yschimke/compose-preview-server/issues/1625)) ([59678ef](https://github.com/yschimke/compose-preview-server/commit/59678ef2f2d21916a3655aa3941e0800d3885f15))

## [3.132.0](https://github.com/yschimke/compose-preview-server/compare/v3.131.0...v3.132.0) (2026-10-12)


### Bug Fixes

* **deps:** move compose-preview-daemon to 3.16.0 for held live sessions on carried documents ([#1621](https://github.com/yschimke/compose-preview-server/issues/1621)) ([0f859f7](https://github.com/yschimke/compose-preview-server/commit/0f859f70761b5c71ddee0a520c6ebc4c63d05657))

## [3.131.0](https://github.com/yschimke/compose-preview-server/compare/v3.130.0...v3.131.0) (2026-10-12)


### Features

* **mcp-app:** number layout boxes with a property legend and add an Audit mode to the render card ([#1615](https://github.com/yschimke/compose-preview-server/issues/1615)) ([a140e71](https://github.com/yschimke/compose-preview-server/commit/a140e7184000af3dab2661181b1a8b44cd1705a5))
* **mcp:** ask default guideline packs when a module publishes none, and show thin previews' widget source ([#1617](https://github.com/yschimke/compose-preview-server/issues/1617)) ([d706f07](https://github.com/yschimke/compose-preview-server/commit/d706f074248ddf1da8598886cfe66930419c92f4))
* **serve:** forward input to document-only previews' live lane when the player daemon can hold the document ([#1609](https://github.com/yschimke/compose-preview-server/issues/1609)) ([a643e0f](https://github.com/yschimke/compose-preview-server/commit/a643e0f73e2512f4b137826b55ee1a1a146a4656))
* **serve:** hold live cmp-jvm sessions for document-only previews on a desktop player daemon ([#1616](https://github.com/yschimke/compose-preview-server/issues/1616)) ([36d7c9e](https://github.com/yschimke/compose-preview-server/commit/36d7c9ef84736751b2ddfc2cf85b933dab63f018))

## [3.130.0](https://github.com/yschimke/compose-preview-server/compare/v3.129.0...v3.130.0) (2026-10-12)


### Features

* **serve:** stage the CMP player for the player-only Android daemon ([#1610](https://github.com/yschimke/compose-preview-server/issues/1610)) ([1f05f8b](https://github.com/yschimke/compose-preview-server/commit/1f05f8be85f09a3ab1f11dcb0a49978e515ef17d))


### Bug Fixes

* **deps:** update dependency ee.schimke.composeai:compose-ai-tools-bom to v2.53.0 ([#1614](https://github.com/yschimke/compose-preview-server/issues/1614)) ([0579de0](https://github.com/yschimke/compose-preview-server/commit/0579de03a4598fb0d568347b6449b272ca6b68ea))
* **deps:** update dependency ee.schimke.composeai:compose-preview-daemon-bom to v3.15.4 ([#1611](https://github.com/yschimke/compose-preview-server/issues/1611)) ([c216e4a](https://github.com/yschimke/compose-preview-server/commit/c216e4a2aab6db7a7908e156f5bb95d0bcbccb35))
* **deps:** update dependency ee.schimke.composeai:compose-preview-ui-builder-bom to v3.109.0 ([#1612](https://github.com/yschimke/compose-preview-server/issues/1612)) ([f5bf003](https://github.com/yschimke/compose-preview-server/commit/f5bf00362281561bb31c0ffc060a1521e131b9da))

## [3.129.0](https://github.com/yschimke/compose-preview-server/compare/v3.128.0...v3.129.0) (2026-10-12)


### Features

* **serve:** stream document-only previews live on the Android players, and stop the renderer menu reading as disabled ([#1608](https://github.com/yschimke/compose-preview-server/issues/1608)) ([b872fcb](https://github.com/yschimke/compose-preview-server/commit/b872fcb94f25ef6947c2d9170f07995e7c390cd8))


### Bug Fixes

* **deps:** update dependency ee.schimke.composeai:compose-ai-tools-bom to v2.52.0 ([#1605](https://github.com/yschimke/compose-preview-server/issues/1605)) ([f46909c](https://github.com/yschimke/compose-preview-server/commit/f46909c2c0d0a87b4b6e31cd36b94327a4e76ea5))
* **deps:** update dependency ee.schimke.composeai:rc-players-bom to v2.9.0 ([#1606](https://github.com/yschimke/compose-preview-server/issues/1606)) ([de2ebea](https://github.com/yschimke/compose-preview-server/commit/de2ebeafe4bd923c00a8d0cba4ff4bb69189f332))

## [3.128.0](https://github.com/yschimke/compose-preview-server/compare/v3.127.0...v3.128.0) (2026-10-12)


### Bug Fixes

* **serve-web:** size the Camaelon canvas from the snapshot before the document header ([#1603](https://github.com/yschimke/compose-preview-server/issues/1603)) ([74f569c](https://github.com/yschimke/compose-preview-server/commit/74f569c28bc92003c496a95440beb93888b94925))

## [3.127.0](https://github.com/yschimke/compose-preview-server/compare/v3.126.0...v3.127.0) (2026-10-12)


### Bug Fixes

* **deps:** take rc-players 2.9.0 so the CMP Wasm lane honours density ([#1601](https://github.com/yschimke/compose-preview-server/issues/1601)) ([03c8ca2](https://github.com/yschimke/compose-preview-server/commit/03c8ca268000afd25505a4ec1072f7bba814ac51))

## [3.126.0](https://github.com/yschimke/compose-preview-server/compare/v3.125.0...v3.126.0) (2026-10-12)


### Features

* **ui-builder:** take compose-ui-builder 3.108.0 for list and object properties ([#1583](https://github.com/yschimke/compose-preview-server/issues/1583)) ([55e8ad8](https://github.com/yschimke/compose-preview-server/commit/55e8ad8b870bbe0a1f414c35c632d786318eba8b))


### Bug Fixes

* **deps:** update dependency ee.schimke.composeai:compose-ai-tools-bom to v2.51.0 ([#1597](https://github.com/yschimke/compose-preview-server/issues/1597)) ([7c11985](https://github.com/yschimke/compose-preview-server/commit/7c11985091a1b4a5f801f0192628dcd0e87ce77e))
* **deps:** update dependency org.jmdns:jmdns to v3.6.4 ([#1589](https://github.com/yschimke/compose-preview-server/issues/1589)) ([fc60c4c](https://github.com/yschimke/compose-preview-server/commit/fc60c4c08f82188e6cfeaee7dce27ecd880ec3c6))
* **deps:** update rc-players to v2.8.0 ([#1598](https://github.com/yschimke/compose-preview-server/issues/1598)) ([eaca8e4](https://github.com/yschimke/compose-preview-server/commit/eaca8e4dd6f6ec23ee3b6682e0b58631b463be14))
* **image:** give the cmp-jvm worker the Skiko native for its own bindings ([#1594](https://github.com/yschimke/compose-preview-server/issues/1594)) ([0e0bce2](https://github.com/yschimke/compose-preview-server/commit/0e0bce2bc67ec6563cb432b6dcf13cbf60b3063d))
* **serve-web:** draw browser Remote Compose lanes at the preview's density ([#1600](https://github.com/yschimke/compose-preview-server/issues/1600)) ([11579e3](https://github.com/yschimke/compose-preview-server/commit/11579e38a5a3cef2ec5bf79276d53135db99e064))
* **serve-web:** never leave the Camaelon JS canvas at the 300×150 default ([#1593](https://github.com/yschimke/compose-preview-server/issues/1593)) ([d242722](https://github.com/yschimke/compose-preview-server/commit/d242722497d6a12ce94f5216243079540531afe0))
* **serve:** draw a document-only catalog's Remote Compose documents at their own density ([#1584](https://github.com/yschimke/compose-preview-server/issues/1584)) ([ff7c1df](https://github.com/yschimke/compose-preview-server/commit/ff7c1dfd54e94d83ebdc2facb79555fb475ab26e))
* **serve:** offer only the Android rc players a catalog can draw, and fall back when the player daemon has no seat ([#1595](https://github.com/yschimke/compose-preview-server/issues/1595)) ([aceeac4](https://github.com/yschimke/compose-preview-server/commit/aceeac4746e06968b5073e4d5991b3659f1ca2a5))

## [3.125.0](https://github.com/yschimke/compose-preview-server/compare/v3.124.0...v3.125.0) (2026-10-11)


### Bug Fixes

* **deps:** compose-ui-builder 3.107.0, compose-ai-tools 2.50.0 and contracts 3.30.0 together ([#1580](https://github.com/yschimke/compose-preview-server/issues/1580)) ([7db152a](https://github.com/yschimke/compose-preview-server/commit/7db152aaff3fe1a1ec28f1fe00c145c1c22dfcc4))
* **serve:** keep a document-only catalog's staged rc comparison out of the player picker ([#1581](https://github.com/yschimke/compose-preview-server/issues/1581)) ([f531cd7](https://github.com/yschimke/compose-preview-server/commit/f531cd7f3a35915aa4287d77ed546634a8775024))

## [3.124.0](https://github.com/yschimke/compose-preview-server/compare/v3.123.0...v3.124.0) (2026-10-11)


### Features

* **mcp:** check_preview_guidelines uses the stored key and OpenAI-compatible endpoints ([#1565](https://github.com/yschimke/compose-preview-server/issues/1565)) ([e2b70c9](https://github.com/yschimke/compose-preview-server/commit/e2b70c9957e40ae1dcb4772539f3f715da370a30))
* **serve:** play doc-only catalogs' Remote Compose documents on a borrowed Android daemon ([#1574](https://github.com/yschimke/compose-preview-server/issues/1574)) ([110689c](https://github.com/yschimke/compose-preview-server/commit/110689c9d32a1e7269bfe3953b7372a3572ebe80))


### Bug Fixes

* **deps:** update dependency ee.schimke.composeai:compose-preview-daemon-bom to v3.15.3 ([#1576](https://github.com/yschimke/compose-preview-server/issues/1576)) ([3ff660b](https://github.com/yschimke/compose-preview-server/commit/3ff660ba200b63e948bb34af17b7cd6702531cc8))
* **serve:** stage the published RC comparison for catalogs of pure documents ([#1573](https://github.com/yschimke/compose-preview-server/issues/1573)) ([432cb0c](https://github.com/yschimke/compose-preview-server/commit/432cb0c16a45385f6e5949f267cf3adc62a8dc09))
* **ui-builder:** fix five MCP problems found by the agent eval ([#1572](https://github.com/yschimke/compose-preview-server/issues/1572)) ([c27a539](https://github.com/yschimke/compose-preview-server/commit/c27a539213fb0ba4609b048e659d91c92bb83d7a))
* **viewer:** show why the CMP Wasm player could not render a document ([#1571](https://github.com/yschimke/compose-preview-server/issues/1571)) ([25efb63](https://github.com/yschimke/compose-preview-server/commit/25efb638b4c23c6564ebb85832d3154ff2cb7722))

## [3.123.0](https://github.com/yschimke/compose-preview-server/compare/v3.122.0...v3.123.0) (2026-10-11)


### Features

* **serve-web:** "On phone" QR code of the preview page on the viewer's export bar ([#1556](https://github.com/yschimke/compose-preview-server/issues/1556)) ([f6ffa89](https://github.com/yschimke/compose-preview-server/commit/f6ffa89a04b343073fb0c7e4a298d08279f03346))
* **serve-web:** mark cards changed since your last visit ([#1551](https://github.com/yschimke/compose-preview-server/issues/1551)) ([842fa06](https://github.com/yschimke/compose-preview-server/commit/842fa067d3694e74be2b47db372ee87f16295219))
* **serve-web:** S / M / L thumbnail size on catalog landings ([#1554](https://github.com/yschimke/compose-preview-server/issues/1554)) ([3eba202](https://github.com/yschimke/compose-preview-server/commit/3eba2022469ba058ed3d78fea5f8dc0b9abcef71))
* **serve-web:** share the Starred row as a link ([#1553](https://github.com/yschimke/compose-preview-server/issues/1553)) ([905cacf](https://github.com/yschimke/compose-preview-server/commit/905cacf059f59ee01d9d893c49b783e1b25b338e))
* **serve-web:** toggle an 8dp grid over the viewer's render ([#1552](https://github.com/yschimke/compose-preview-server/issues/1552)) ([c133d5a](https://github.com/yschimke/compose-preview-server/commit/c133d5af8002ad8a2bd8cc3414de2ae7a6667c6a))


### Bug Fixes

* Codex review findings from [#1461](https://github.com/yschimke/compose-preview-server/issues/1461), [#1486](https://github.com/yschimke/compose-preview-server/issues/1486), [#1488](https://github.com/yschimke/compose-preview-server/issues/1488), [#1516](https://github.com/yschimke/compose-preview-server/issues/1516), [#1521](https://github.com/yschimke/compose-preview-server/issues/1521) and [#1527](https://github.com/yschimke/compose-preview-server/issues/1527) ([#1538](https://github.com/yschimke/compose-preview-server/issues/1538)) ([7243984](https://github.com/yschimke/compose-preview-server/commit/7243984abf45632eb4a808d3ab30bfd52d9dc9f5))
* **deploy:** restart the box that was written, after prune clears too, and only on a readable status ([#1559](https://github.com/yschimke/compose-preview-server/issues/1559)) ([9fbd1e4](https://github.com/yschimke/compose-preview-server/commit/9fbd1e4c476d008b913ab1952bbb99de29e19753))
* **deps:** update dependency ee.schimke.composeai:compose-preview-contracts-bom to v3.28.0 ([#1549](https://github.com/yschimke/compose-preview-server/issues/1549)) ([350a5ce](https://github.com/yschimke/compose-preview-server/commit/350a5ce03c34eff7108d407854334f49beabd98d))
* **mcp:** retain rendered preview when resource refresh fails ([#1555](https://github.com/yschimke/compose-preview-server/issues/1555)) ([8c1c2e4](https://github.com/yschimke/compose-preview-server/commit/8c1c2e4f587767973f29419a2247da251e29d070))
* **serve-web:** name the in-browser RC player on the stage badge, not Snapshot ([#1558](https://github.com/yschimke/compose-preview-server/issues/1558)) ([449e537](https://github.com/yschimke/compose-preview-server/commit/449e537471bba9055de2cdd0787976bf2b8dc829))
* **serve:** fetch published RC documents off the request thread, and 503 a throttle ([#1550](https://github.com/yschimke/compose-preview-server/issues/1550)) ([2536998](https://github.com/yschimke/compose-preview-server/commit/2536998f316c7b32fd64cad84eff732965dbc329))
* **serve:** pass a design's catalog to the UI-builder renderer ([#1547](https://github.com/yschimke/compose-preview-server/issues/1547)) ([02f32c3](https://github.com/yschimke/compose-preview-server/commit/02f32c3620e010207011a4c84e4203386811e3eb))
* **ui-builder:** serve project workspace on rooted hosts ([#1543](https://github.com/yschimke/compose-preview-server/issues/1543)) ([1148d2d](https://github.com/yschimke/compose-preview-server/commit/1148d2da685d18ca63c0e88292de24b5945238b1))

## [3.122.0](https://github.com/yschimke/compose-preview-server/compare/v3.121.0...v3.122.0) (2026-10-11)


### Features

* **serve-web:** a "Recently viewed" row on the front door and catalog landings ([#1536](https://github.com/yschimke/compose-preview-server/issues/1536)) ([8c89ca6](https://github.com/yschimke/compose-preview-server/commit/8c89ca6774ca7b28d6e7c12996dd327f7ccae8f1))
* **serve-web:** present the viewer's stage full screen ([#1539](https://github.com/yschimke/compose-preview-server/issues/1539)) ([28a25dd](https://github.com/yschimke/compose-preview-server/commit/28a25dd9993699a4406391096b4e38ef1a6ae91a))
* **serve-web:** press / to focus the page's filter box ([#1535](https://github.com/yschimke/compose-preview-server/issues/1535)) ([c39d461](https://github.com/yschimke/compose-preview-server/commit/c39d461d8c2f627b85c77fa7d665ea1c80e0291c))
* **serve-web:** star catalogs and previews and pin them to the top ([#1533](https://github.com/yschimke/compose-preview-server/issues/1533)) ([49c0db1](https://github.com/yschimke/compose-preview-server/commit/49c0db1b75b57621d33ed0f554cd084ebfa423d7))
* **serve:** replay published Remote Compose documents ([#1537](https://github.com/yschimke/compose-preview-server/issues/1537)) ([0b726e9](https://github.com/yschimke/compose-preview-server/commit/0b726e906161bfade0a8501812474e97ad8269c9))
* **viewer:** click the preview id to copy it ([#1534](https://github.com/yschimke/compose-preview-server/issues/1534)) ([8b8b339](https://github.com/yschimke/compose-preview-server/commit/8b8b3392a2d46ba75a689cdd1458b23e551a7045))


### Bug Fixes

* **deps:** update dependency ee.schimke.composeai:compose-preview-contracts-bom to v3.27.0 ([#1545](https://github.com/yschimke/compose-preview-server/issues/1545)) ([6ca567c](https://github.com/yschimke/compose-preview-server/commit/6ca567c6a23a6a00e02bd6b483021efefc660627))
* **deps:** update UI Builder to 3.105.0 ([#1544](https://github.com/yschimke/compose-preview-server/issues/1544)) ([e7a8c8d](https://github.com/yschimke/compose-preview-server/commit/e7a8c8df34b9f99a76c5e3bd0a4d5cab47808f50))
* **serve:** a bundle the verifier rejects fails the upload instead of a 500 ([#1548](https://github.com/yschimke/compose-preview-server/issues/1548)) ([7786b7b](https://github.com/yschimke/compose-preview-server/commit/7786b7bf2bec6e05f28539f8c16564e97d3708a0))

## [3.121.0](https://github.com/yschimke/compose-preview-server/compare/v3.120.0...v3.121.0) (2026-10-11)


### Features

* **catalog:** register Remote Compose examples on preview ([#1521](https://github.com/yschimke/compose-preview-server/issues/1521)) ([385946b](https://github.com/yschimke/compose-preview-server/commit/385946b82ad6e713c95e18ce46725ef4910efbf7))
* **deploy:** ui.coo.ee serves the UI builder at its root ([#1525](https://github.com/yschimke/compose-preview-server/issues/1525)) ([f003451](https://github.com/yschimke/compose-preview-server/commit/f003451c8b2f9f2bb309f3896e12767815fa91fb))
* **serve:** withhold a catalog-owned UI-builder catalog that does not compose, and say why, instead of falling back ([#1527](https://github.com/yschimke/compose-preview-server/issues/1527)) ([866ead1](https://github.com/yschimke/compose-preview-server/commit/866ead12c727f2a9e52d774666a755a14db999fe))


### Bug Fixes

* **ci:** keep owned catalog health documentation catalog-neutral ([#1532](https://github.com/yschimke/compose-preview-server/issues/1532)) ([93ddc31](https://github.com/yschimke/compose-preview-server/commit/93ddc31e0e052f26ae00dab582a0afbe52a6f121))
* **deploy:** turn ui.coo.ee's host root back off ([#1529](https://github.com/yschimke/compose-preview-server/issues/1529)) ([ba8ff12](https://github.com/yschimke/compose-preview-server/commit/ba8ff121caf791badc1bc178d6a06043da67d6f1))
* **deps:** compose-ui-builder 3.104.0, whose editor reads its base path from the page so ui.coo.ee can serve it at the root ([#1522](https://github.com/yschimke/compose-preview-server/issues/1522)) ([0a1aaba](https://github.com/yschimke/compose-preview-server/commit/0a1aabae2c5c5e0a65cf1f3d0c888bdc1353b3e6))
* **deps:** update dependency ee.schimke.composeai:compose-ai-tools-bom to v2.43.0 ([#1523](https://github.com/yschimke/compose-preview-server/issues/1523)) ([8ce34fa](https://github.com/yschimke/compose-preview-server/commit/8ce34fa1d055cd7630943b8517565e2d7e70c518))
* **serve:** a rooted UI-builder page carries its /ui-builder/ headers, and root mode needs an editor that reads its base path ([#1531](https://github.com/yschimke/compose-preview-server/issues/1531)) ([f28c72c](https://github.com/yschimke/compose-preview-server/commit/f28c72c0412581583cf3f3a6bf3dd83e86c033f3))
* **serve:** read a Builder catalog's record by its delivery system, so owned wear-m3 keeps its templates ([#1526](https://github.com/yschimke/compose-preview-server/issues/1526)) ([03730bd](https://github.com/yschimke/compose-preview-server/commit/03730bde56d982ddd407abf442357f30928b327b))
* **ui-builder:** honor project collaboration in listings and branches ([#1520](https://github.com/yschimke/compose-preview-server/issues/1520)) ([3e2d65a](https://github.com/yschimke/compose-preview-server/commit/3e2d65a623837e0d6428402dad65168764689b2a))

## [3.120.0](https://github.com/yschimke/compose-preview-server/compare/v3.119.0...v3.120.0) (2026-10-10)


### Features

* **deploy:** preview.coo.ee owns m3-catalog, wear-m3, remote-m3 and remote-widgets in the UI builder ([#1514](https://github.com/yschimke/compose-preview-server/issues/1514)) ([be226d7](https://github.com/yschimke/compose-preview-server/commit/be226d7348b542b77a0b6d8679d64a9af4200ab1))
* **deploy:** restart the box through the deploy hook when published config owes one, so config changes need no SSH ([#1512](https://github.com/yschimke/compose-preview-server/issues/1512)) ([85d25cc](https://github.com/yschimke/compose-preview-server/commit/85d25ccc2ec56054d14c1bab2c6fc5b0ae5b0bfa))
* **deploy:** send UI-builder navigations to SERVE_UI_BUILDER_HOST from the committed Caddyfile ([#1516](https://github.com/yschimke/compose-preview-server/issues/1516)) ([a995f60](https://github.com/yschimke/compose-preview-server/commit/a995f60afffedbc962f02627e5e3af694927168f))
* **serve:** serve the UI builder at the root of its own host, behind --ui-builder-host-root ([#1518](https://github.com/yschimke/compose-preview-server/issues/1518)) ([ffa788f](https://github.com/yschimke/compose-preview-server/commit/ffa788fc2896979e0289446c341cf273734ad780))
* **ui-builder:** add projects with GitHub-backed working copies ([#1519](https://github.com/yschimke/compose-preview-server/issues/1519)) ([e0f7ec9](https://github.com/yschimke/compose-preview-server/commit/e0f7ec9e90f2e4fcbc87124c21a6a4170758f6ae))


### Bug Fixes

* **oauth:** resume callbacks from resolved approval pages ([#1517](https://github.com/yschimke/compose-preview-server/issues/1517)) ([ac9294d](https://github.com/yschimke/compose-preview-server/commit/ac9294de880e49d21195851aa04ace32ad7a3b42))

## [3.119.0](https://github.com/yschimke/compose-preview-server/compare/v3.118.0...v3.119.0) (2026-10-10)


### Features

* request and inspect guideline reviews in the MCP viewer ([#1505](https://github.com/yschimke/compose-preview-server/issues/1505)) ([96de961](https://github.com/yschimke/compose-preview-server/commit/96de961bdb14aa7539858ef43db988f639b254a8))


### Bug Fixes

* **deps:** update dependency ee.schimke.composeai:compose-ai-tools-bom to v2.42.0 ([#1510](https://github.com/yschimke/compose-preview-server/issues/1510)) ([3494aa9](https://github.com/yschimke/compose-preview-server/commit/3494aa91890c8a7fbcb9339b250caafb5d3aa17b))
* **deps:** update dependency ee.schimke.composeai:compose-preview-contracts-bom to v3.26.0 ([#1511](https://github.com/yschimke/compose-preview-server/issues/1511)) ([8424207](https://github.com/yschimke/compose-preview-server/commit/84242075dc229311b027e5301c503725fd0b2d4e))
* fit audit controls within the MCP viewer frame ([#1509](https://github.com/yschimke/compose-preview-server/issues/1509)) ([0280db7](https://github.com/yschimke/compose-preview-server/commit/0280db70555414936feab4d2adae10c111836d4d))
* **mcp:** read a preview's guidelines surface and profile from its manifest entry ([#1500](https://github.com/yschimke/compose-preview-server/issues/1500)) ([2fc5dc1](https://github.com/yschimke/compose-preview-server/commit/2fc5dc1469117a549c03951d19a76bfe00fe1e22))
* persist MCP OAuth client registrations across restarts ([#1507](https://github.com/yschimke/compose-preview-server/issues/1507)) ([003feb8](https://github.com/yschimke/compose-preview-server/commit/003feb83ab389a36b53cbf06147834a4abed791c))

## [3.118.0](https://github.com/yschimke/compose-preview-server/compare/v3.117.0...v3.118.0) (2026-10-10)


### Features

* compare checked-in UID references and open editor snapshots ([#1495](https://github.com/yschimke/compose-preview-server/issues/1495)) ([7275fb7](https://github.com/yschimke/compose-preview-server/commit/7275fb7f4f7fdf743382afd845a0630ed423f8cf))


### Bug Fixes

* **deps:** compose-ui-builder 3.103.0, which drops the jetcaster template, honours a record component's shelfRole and refreshes the remote-m3 record ([#1501](https://github.com/yschimke/compose-preview-server/issues/1501)) ([eca9a25](https://github.com/yschimke/compose-preview-server/commit/eca9a25de030024b8042e3e64419569f11ea5549))
* **deps:** update dependency ee.schimke.composeai:compose-ai-tools-bom to v2.39.2 ([#1492](https://github.com/yschimke/compose-preview-server/issues/1492)) ([8303624](https://github.com/yschimke/compose-preview-server/commit/83036241b3b1e6b14dd77c8be4f689cd300cbd1a))
* **deps:** update dependency ee.schimke.composeai:compose-ai-tools-bom to v2.40.0 ([#1499](https://github.com/yschimke/compose-preview-server/issues/1499)) ([310d1b2](https://github.com/yschimke/compose-preview-server/commit/310d1b2648121352ac2cc919ef74aced76e39f09))
* **deps:** update dependency ee.schimke.composeai:compose-ai-tools-bom to v2.41.0 ([#1502](https://github.com/yschimke/compose-preview-server/issues/1502)) ([313cc3c](https://github.com/yschimke/compose-preview-server/commit/313cc3c1d2cd0eab16770fb5681df4654b1797cb))
* **deps:** update dependency ee.schimke.composeai:compose-preview-contracts-bom to v3.25.0 ([#1414](https://github.com/yschimke/compose-preview-server/issues/1414)) ([f445e80](https://github.com/yschimke/compose-preview-server/commit/f445e8065f7541f1d70daf9fb29c3b1b6542e216))
* **deps:** update dependency ee.schimke.composeai:compose-preview-daemon-bom to v3.15.2 ([#1496](https://github.com/yschimke/compose-preview-server/issues/1496)) ([8f94bc0](https://github.com/yschimke/compose-preview-server/commit/8f94bc0fba690904f789571f4cd8d6d829ee5af7))
* **security:** sandbox catalog app pages and keep the guidelines key out of build children ([#1491](https://github.com/yschimke/compose-preview-server/issues/1491)) ([0c08bf1](https://github.com/yschimke/compose-preview-server/commit/0c08bf1853f5d0934054568b92d9b0d66419086b))
* **serve:** report registry catalogs from the latest sync read on /status ([#1498](https://github.com/yschimke/compose-preview-server/issues/1498)) ([9a81644](https://github.com/yschimke/compose-preview-server/commit/9a81644ea94d2ca2c36b3ebd8bfc1b5a31b3a1b5))

## [3.117.0](https://github.com/yschimke/compose-preview-server/compare/v3.116.0...v3.117.0) (2026-10-10)


### Features

* **guidelines:** preview_guidelines_prompt and check_preview_guidelines MCP tools ([#1483](https://github.com/yschimke/compose-preview-server/issues/1483)) ([34b6f7e](https://github.com/yschimke/compose-preview-server/commit/34b6f7e0fd649c01451bd55806ab93bce0c24c14))
* **guidelines:** serve each preview's guideline result as a data product ([#1488](https://github.com/yschimke/compose-preview-server/issues/1488)) ([e9c5e78](https://github.com/yschimke/compose-preview-server/commit/e9c5e78cc05cad23f04228c8d6d64ea71764cf8d))


### Bug Fixes

* **deps:** compose-ai-tools 2.39.1, compose-preview-daemon 3.15.1 and ui-builder 3.102.0 ([#1489](https://github.com/yschimke/compose-preview-server/issues/1489)) ([7395c4a](https://github.com/yschimke/compose-preview-server/commit/7395c4a725373a91dd21af43e7819d5b6c3a3fe0))
* **deps:** update dependency ee.schimke.composeai:compose-ai-tools-bom to v2.38.0 ([#1485](https://github.com/yschimke/compose-preview-server/issues/1485)) ([de86bc5](https://github.com/yschimke/compose-preview-server/commit/de86bc50bc38b2d32d7725ff1a7e19137986fa50))
* **deps:** update dependency ee.schimke.composeai:compose-ai-tools-bom to v2.39.0 ([#1487](https://github.com/yschimke/compose-preview-server/issues/1487)) ([dc16244](https://github.com/yschimke/compose-preview-server/commit/dc162441ec3d77d065674e2d0b7cca8490c2b388))
* **guidelines:** review findings from [#1424](https://github.com/yschimke/compose-preview-server/issues/1424), [#1432](https://github.com/yschimke/compose-preview-server/issues/1432), [#1468](https://github.com/yschimke/compose-preview-server/issues/1468), [#1471](https://github.com/yschimke/compose-preview-server/issues/1471), [#1482](https://github.com/yschimke/compose-preview-server/issues/1482) and [#1483](https://github.com/yschimke/compose-preview-server/issues/1483) ([#1486](https://github.com/yschimke/compose-preview-server/issues/1486)) ([43ab970](https://github.com/yschimke/compose-preview-server/commit/43ab970dda61d2e180e4442fd897abc6278bedfe))

## [3.116.0](https://github.com/yschimke/compose-preview-server/compare/v3.115.0...v3.116.0) (2026-10-09)


### Features

* **guidelines:** contracts 3.22.0, and Remote Compose profiles in the guidelines check ([#1482](https://github.com/yschimke/compose-preview-server/issues/1482)) ([dc4b7a6](https://github.com/yschimke/compose-preview-server/commit/dc4b7a6ff053d1366ffc4662e32feb8cc1f6dc02))
* **serve:** report what blocks owning a shadowed catalog — its losses, not only its findings ([#1479](https://github.com/yschimke/compose-preview-server/issues/1479)) ([544017c](https://github.com/yschimke/compose-preview-server/commit/544017c58088a7b3e27196a421e9197de72c541e))
* **serve:** serve Compose's Noto fallback slices same-origin ([#1478](https://github.com/yschimke/compose-preview-server/issues/1478)) ([852a69e](https://github.com/yschimke/compose-preview-server/commit/852a69e283cd6cf16ba025ab65aa802d7edd2129))


### Bug Fixes

* **deps:** compose-ui-builder 3.100.0, which fetches Noto fallback fonts through the host ([#1481](https://github.com/yschimke/compose-preview-server/issues/1481)) ([2c54d8c](https://github.com/yschimke/compose-preview-server/commit/2c54d8c714fb690d7fe95ed36dce798269b86365))
* **deps:** compose-ui-builder 3.99.0, which writes Remote Compose Kotlin source in every build ([#1475](https://github.com/yschimke/compose-preview-server/issues/1475)) ([9a368bb](https://github.com/yschimke/compose-preview-server/commit/9a368bba6ae0ef68c1ae7410beb5bcd1e912acb0))

## [3.115.0](https://github.com/yschimke/compose-preview-server/compare/v3.114.0...v3.115.0) (2026-10-09)


### Features

* **deploy:** manage non-secret settings in settings.json instead of .env ([#1473](https://github.com/yschimke/compose-preview-server/issues/1473)) ([d29be36](https://github.com/yschimke/compose-preview-server/commit/d29be3656c319c53600208c3fa7c4bcdb27ac201))
* **deploy:** preview.coo.ee's non-secret settings in settings.json ([#1474](https://github.com/yschimke/compose-preview-server/issues/1474)) ([2f42296](https://github.com/yschimke/compose-preview-server/commit/2f4229619de1c32a1bee0c4ca783cf516f51190c))
* **guidelines:** each catalog's own rules and pictures, the model that answered, and a Jev evidence triage ([#1471](https://github.com/yschimke/compose-preview-server/issues/1471)) ([b878f43](https://github.com/yschimke/compose-preview-server/commit/b878f43cd8652a9259fca8370f185b2266941e0e))

## [3.114.0](https://github.com/yschimke/compose-preview-server/compare/v3.113.0...v3.114.0) (2026-10-09)


### Features

* **guidelines:** run the check on the server's key from the editor, for allowed users ([#1468](https://github.com/yschimke/compose-preview-server/issues/1468)) ([5802cb5](https://github.com/yschimke/compose-preview-server/commit/5802cb57350f918713a304f5830c10eae02c9722))

## [3.113.0](https://github.com/yschimke/compose-preview-server/compare/v3.112.0...v3.113.0) (2026-10-09)


### Features

* **deploy:** shadow remote-m3, m3-catalog and remote-widgets on preview.coo.ee ([#1462](https://github.com/yschimke/compose-preview-server/issues/1462)) ([f9c84fe](https://github.com/yschimke/compose-preview-server/commit/f9c84fe94b382710a67e17681204dd5156f4c4bc))


### Bug Fixes

* **deps:** compose-ui-builder 3.98.0, which draws a launcher widget's adaptive layout at the slot its frame picks ([#1466](https://github.com/yschimke/compose-preview-server/issues/1466)) ([2d30448](https://github.com/yschimke/compose-preview-server/commit/2d30448be596564d4fdbf11b74534cbf8b8ce2c4))
* **docs:** accept untagged AndroidX Remote Compose headers on /docs ([#1464](https://github.com/yschimke/compose-preview-server/issues/1464)) ([5399124](https://github.com/yschimke/compose-preview-server/commit/5399124048e81f662b82425c01e85798e6ae0170))
* **rc-player:** resolve the TS player from Central and keep its custom host inert ([#1465](https://github.com/yschimke/compose-preview-server/issues/1465)) ([3f0c06f](https://github.com/yschimke/compose-preview-server/commit/3f0c06fee359313b0c2c543eeae99b200c1f505c))
* **ui-builder:** compose a published catalog against the record published beside it ([#1461](https://github.com/yschimke/compose-preview-server/issues/1461)) ([fe4ad46](https://github.com/yschimke/compose-preview-server/commit/fe4ad46882ccdc59f8cbeb2a57375ad9c4b10abc))
* **ui-builder:** log the exception behind "UI-builder service failed" ([#1467](https://github.com/yschimke/compose-preview-server/issues/1467)) ([120a848](https://github.com/yschimke/compose-preview-server/commit/120a8487c9089aed47b8d8420efe777e10e6d845))

## [3.112.0](https://github.com/yschimke/compose-preview-server/compare/v3.111.0...v3.112.0) (2026-10-09)


### Features

* **docs:** draw a shared .rc with the server-side cmp-jvm player ([#1460](https://github.com/yschimke/compose-preview-server/issues/1460)) ([330d49c](https://github.com/yschimke/compose-preview-server/commit/330d49ce7452940919fcae8b18e2d79ff3d61e61))
* **docs:** toggle a shared .rc between the TypeScript and CMP players ([#1458](https://github.com/yschimke/compose-preview-server/issues/1458)) ([1534b5e](https://github.com/yschimke/compose-preview-server/commit/1534b5e95ab6abf742e7cc9dba44d152c2e1e170))


### Bug Fixes

* **deps:** compose-ui-builder 3.96.0, so a new design no longer freezes the editor ([#1457](https://github.com/yschimke/compose-preview-server/issues/1457)) ([3602f79](https://github.com/yschimke/compose-preview-server/commit/3602f79ed2c60d0fba1101975874d5fc34a421bb))
* **deps:** update androidx-compose to v1.0.0-alpha21 ([#1447](https://github.com/yschimke/compose-preview-server/issues/1447)) ([fd038f1](https://github.com/yschimke/compose-preview-server/commit/fd038f1ae8df727f6db9c3bd6d03c087a388bb5f))
* **deps:** update compose-multiplatform to v1.3.0 ([#1455](https://github.com/yschimke/compose-preview-server/issues/1455)) ([5dd5271](https://github.com/yschimke/compose-preview-server/commit/5dd5271f4095cf052b29c7d25887f69295df66ba))
* **deps:** update dependency ee.schimke.composeai:rc-players-bom to v2.2.1 ([#1456](https://github.com/yschimke/compose-preview-server/issues/1456)) ([f6d2935](https://github.com/yschimke/compose-preview-server/commit/f6d2935ba9751d3a3c4fe5fbc549b1792f520ed7))
* **deps:** update dependency io.github.classgraph:classgraph to v4.8.197 ([#1448](https://github.com/yschimke/compose-preview-server/issues/1448)) ([1bd2ade](https://github.com/yschimke/compose-preview-server/commit/1bd2ade4816f8efe0814ebfe4c407461f2922e70))
* **deps:** update kotlin to v2.4.21 ([#1449](https://github.com/yschimke/compose-preview-server/issues/1449)) ([1d3e060](https://github.com/yschimke/compose-preview-server/commit/1d3e0607060cbc67da6483dc2bcef1f650362f28))

## [3.111.0](https://github.com/yschimke/compose-preview-server/compare/v3.110.0...v3.111.0) (2026-10-08)


### Features

* **deploy:** serve a2ui-catalog and glimmer-catalog as catalog-owned UI-builder catalogs on preview.coo.ee ([#1437](https://github.com/yschimke/compose-preview-server/issues/1437)) ([d417364](https://github.com/yschimke/compose-preview-server/commit/d4173644014b73e883ffebb1086eb8ff211cad3f))
* **deploy:** shadow wear-m3 on preview.coo.ee before owning it ([#1443](https://github.com/yschimke/compose-preview-server/issues/1443)) ([1fc0895](https://github.com/yschimke/compose-preview-server/commit/1fc08954cae18c2810ba71709a0d5fcc828a4663))
* **ui-builder:** export variable font text with its flexpress declaration ([#1440](https://github.com/yschimke/compose-preview-server/issues/1440)) ([076d26b](https://github.com/yschimke/compose-preview-server/commit/076d26bf2932e9442765b7342eb4f41f254cebf0))
* **ui-builder:** shadow a catalog before owning it, from catalogs.json ([#1439](https://github.com/yschimke/compose-preview-server/issues/1439)) ([78d9acf](https://github.com/yschimke/compose-preview-server/commit/78d9acf2e8534d284219d9f53788bbef9b3de1f3))


### Bug Fixes

* **deps:** compose-ui-builder 3.95.0, which main already calls ([#1442](https://github.com/yschimke/compose-preview-server/issues/1442)) ([a740bdb](https://github.com/yschimke/compose-preview-server/commit/a740bdb360726a3c0c074ed03fadec5f1dcdbc14))
* **guidelines:** draw a reader's frames in order; read applicable Wear rules from the request ([#1434](https://github.com/yschimke/compose-preview-server/issues/1434)) ([2264b75](https://github.com/yschimke/compose-preview-server/commit/2264b752db88cbb08360384520f54686c05e4628))
* **ui-builder:** bump composeai-ui-builder to 3.95.0, which [#1440](https://github.com/yschimke/compose-preview-server/issues/1440) already calls ([#1441](https://github.com/yschimke/compose-preview-server/issues/1441)) ([1c28d13](https://github.com/yschimke/compose-preview-server/commit/1c28d134e3df769aa8e5f00eed1acc66a1431833))

## [3.110.0](https://github.com/yschimke/compose-preview-server/compare/v3.109.0...v3.110.0) (2026-10-08)


### Features

* **ui-builder:** maintain the builder's catalog settings in catalogs.json, over the admin API ([#1433](https://github.com/yschimke/compose-preview-server/issues/1433)) ([ef9ac9a](https://github.com/yschimke/compose-preview-server/commit/ef9ac9a1c8a63ec05b43513d7b2df4d95b37ef54))
* **ui-builder:** ui-builder 3.94.0, launcher widget previews on the launcher grid ([#1431](https://github.com/yschimke/compose-preview-server/issues/1431)) ([d048200](https://github.com/yschimke/compose-preview-server/commit/d0482007bc660e4e2092ec52515380802217cbc9))


### Bug Fixes

* **deps:** update dependency ee.schimke.composeai:compose-ai-tools-bom to v2.35.1 ([#1429](https://github.com/yschimke/compose-preview-server/issues/1429)) ([420c1e4](https://github.com/yschimke/compose-preview-server/commit/420c1e42153986d6fbf273b016f816a836aaae00))


### Performance Improvements

* **guidelines:** serve guideline pictures from the thumbnail cache, within a time budget ([#1432](https://github.com/yschimke/compose-preview-server/issues/1432)) ([4594a03](https://github.com/yschimke/compose-preview-server/commit/4594a034175f18e54d6ec72dc04b5d35f795a28f))

## [3.109.0](https://github.com/yschimke/compose-preview-server/compare/v3.108.0...v3.109.0) (2026-10-08)


### Features

* **deploy:** serve remote-widgets on preview.coo.ee ([#1428](https://github.com/yschimke/compose-preview-server/issues/1428)) ([5c7ce3c](https://github.com/yschimke/compose-preview-server/commit/5c7ce3c10368e1d6464d8f8ed4d9b7f5596f987c))
* **guidelines:** prompt, shared result and agent tools over MCP and REST ([#1424](https://github.com/yschimke/compose-preview-server/issues/1424)) ([9b98c5f](https://github.com/yschimke/compose-preview-server/commit/9b98c5fe23712d781c8cf8315c4895943054a397))
* **ui-builder:** ui-builder 3.93.0, and theme typefaces written for the bundle a design compiles against ([#1426](https://github.com/yschimke/compose-preview-server/issues/1426)) ([3271c57](https://github.com/yschimke/compose-preview-server/commit/3271c57d6dc45dddec6f977abc278dc5aedd7ecf))

## [3.108.0](https://github.com/yschimke/compose-preview-server/compare/v3.107.0...v3.108.0) (2026-10-07)


### Features

* **ui-builder:** show the guidelines model a device picture and an unrolled one ([#1422](https://github.com/yschimke/compose-preview-server/issues/1422)) ([ca41da5](https://github.com/yschimke/compose-preview-server/commit/ca41da502c94ac239dfe787739e4928284b7d0f4))


### Bug Fixes

* **deps:** update composeai-ui-builder to 3.92.0 ([#1423](https://github.com/yschimke/compose-preview-server/issues/1423)) ([8814def](https://github.com/yschimke/compose-preview-server/commit/8814def877bb5693011ccb1cd73465228cd7331d))
* **harness:** the thread test that fails on main since ui-builder 3.91.0 ([#1419](https://github.com/yschimke/compose-preview-server/issues/1419)) ([d96500a](https://github.com/yschimke/compose-preview-server/commit/d96500aba472d2a6260142a089fd629f145c5843))

## [3.107.0](https://github.com/yschimke/compose-preview-server/compare/v3.106.0...v3.107.0) (2026-10-07)


### Features

* **ui-builder:** a guidelines check on a shared OpenRouter key, for named users and orgs ([#1411](https://github.com/yschimke/compose-preview-server/issues/1411)) ([6619df2](https://github.com/yschimke/compose-preview-server/commit/6619df2f89afaeeabdbafcf37191e7e093419cf6))


### Bug Fixes

* **deps:** update dependency ee.schimke.composeai:compose-preview-daemon-bom to v3.14.1 ([#1418](https://github.com/yschimke/compose-preview-server/issues/1418)) ([e6b0ea8](https://github.com/yschimke/compose-preview-server/commit/e6b0ea83ef14e6208ddfe72b3a3fc94b5ea9ce25))
* **deps:** update dependency ee.schimke.composeai:compose-preview-ui-builder-bom to v3.90.0 ([#1415](https://github.com/yschimke/compose-preview-server/issues/1415)) ([e6f1b37](https://github.com/yschimke/compose-preview-server/commit/e6f1b3727fb1ef65df27501b33830b85b34a29e4))
* **ui-builder:** contracts 3.20.0, and the screen export refuses a remoteCall by name ([#1416](https://github.com/yschimke/compose-preview-server/issues/1416)) ([50c52db](https://github.com/yschimke/compose-preview-server/commit/50c52db1db5139e1da6e5156df32e2d8e91f9a57))

## [3.106.0](https://github.com/yschimke/compose-preview-server/compare/v3.105.0...v3.106.0) (2026-10-07)


### Features

* **ui-builder:** GET a design's document over REST, and say why design needs /mcp ([#1407](https://github.com/yschimke/compose-preview-server/issues/1407)) ([f62a2ec](https://github.com/yschimke/compose-preview-server/commit/f62a2ec0ac8203d35079c12db9ea5a39d3bfc612))


### Bug Fixes

* **deploy:** gate the rollout on the catalogs this repository declares ([#1405](https://github.com/yschimke/compose-preview-server/issues/1405)) ([11bd79c](https://github.com/yschimke/compose-preview-server/commit/11bd79c11354f633bc80b12caf57a748835b55cb))
* **deps:** compose-ui-builder 3.89.0, which checks a typed map's values in the readiness gate ([#1408](https://github.com/yschimke/compose-preview-server/issues/1408)) ([c810dff](https://github.com/yschimke/compose-preview-server/commit/c810dffd88cd31925b2ad63735110e3d089d460b))
* **serve:** play Wear widget previews with the CMP player, behind a flag ([#1410](https://github.com/yschimke/compose-preview-server/issues/1410)) ([fb8265d](https://github.com/yschimke/compose-preview-server/commit/fb8265d11dd058584c62a1807909079cd726669d))

## [3.105.0](https://github.com/yschimke/compose-preview-server/compare/v3.104.0...v3.105.0) (2026-10-07)


### Features

* **ui-builder:** one-row folder picker, toggled, no "All designs" ([#1389](https://github.com/yschimke/compose-preview-server/issues/1389)) ([d5baa7d](https://github.com/yschimke/compose-preview-server/commit/d5baa7da92473d071b67128668d1bfb5a5d67a98))


### Bug Fixes

* **auth:** clear stale narrower-domain cookies so sign-in works again ([#1399](https://github.com/yschimke/compose-preview-server/issues/1399)) ([8d3dba2](https://github.com/yschimke/compose-preview-server/commit/8d3dba22dc5415163342ba328023b6e855c514e9))
* **deps:** compose-ui-builder 3.87.0, which exports remote-m3/remote-icon ([#1400](https://github.com/yschimke/compose-preview-server/issues/1400)) ([e0b971d](https://github.com/yschimke/compose-preview-server/commit/e0b971d3886ff8bdbfa0cf13a559626001495545))
* **deps:** compose-ui-builder 3.88.0, which frames widgets only in the predefined host shapes ([#1402](https://github.com/yschimke/compose-preview-server/issues/1402)) ([b470c30](https://github.com/yschimke/compose-preview-server/commit/b470c30f6f7a41bb3a4673b1a190035eb97a5605))
* **deps:** update dependency ee.schimke.composeai:compose-ai-tools-bom to v2.35.0 ([#1398](https://github.com/yschimke/compose-preview-server/issues/1398)) ([6e26885](https://github.com/yschimke/compose-preview-server/commit/6e26885658a77da4afe6dd8ab70f0b2c5778dd3d))
* **deps:** update dependency ee.schimke.composeai:compose-preview-contracts-bom to v3.19.0 ([#1393](https://github.com/yschimke/compose-preview-server/issues/1393)) ([977c1ad](https://github.com/yschimke/compose-preview-server/commit/977c1ad040a3d0885804acb896124e48a7f10ca2))
* **mcp:** route design files and refresh projects ([#1395](https://github.com/yschimke/compose-preview-server/issues/1395)) ([1a58061](https://github.com/yschimke/compose-preview-server/commit/1a58061c59ff61217cbb3fc3660742755508bb38))
* **serve:** redraw design thumbnails when the renderer changes ([#1403](https://github.com/yschimke/compose-preview-server/issues/1403)) ([e42a95b](https://github.com/yschimke/compose-preview-server/commit/e42a95b73ad171a36bc3c738eb62d93525a84aa8))
* **serve:** use the builder domain in the homepage link ([#1396](https://github.com/yschimke/compose-preview-server/issues/1396)) ([db5ab32](https://github.com/yschimke/compose-preview-server/commit/db5ab3236fe3d94d7fbda73bf07e0030ae86da87))

## [3.104.0](https://github.com/yschimke/compose-preview-server/compare/v3.103.0...v3.104.0) (2026-10-05)


### Features

* **ui-builder:** lead the designs page with its folders ([#1386](https://github.com/yschimke/compose-preview-server/issues/1386)) ([bbc9666](https://github.com/yschimke/compose-preview-server/commit/bbc966669cb0b95636cd5ee206a235cf733902c5))


### Bug Fixes

* compile widget thumbnails only for callers with the export capability ([#1382](https://github.com/yschimke/compose-preview-server/issues/1382)) ([2f68dcd](https://github.com/yschimke/compose-preview-server/commit/2f68dcd53907ddec24362ce4dc0acc5c8eff75e2))
* **deps:** update dependency ee.schimke.composeai:compose-ai-tools-bom to v2.34.1 ([#1383](https://github.com/yschimke/compose-preview-server/issues/1383)) ([026da5c](https://github.com/yschimke/compose-preview-server/commit/026da5c7ad25d69dad76fdc0915618d590931473))
* **deps:** update dependency ee.schimke.composeai:compose-preview-ui-builder-bom to v3.83.0 ([#1385](https://github.com/yschimke/compose-preview-server/issues/1385)) ([3f9434e](https://github.com/yschimke/compose-preview-server/commit/3f9434e5c14cdaba4bdcc60da895588fe4adbe82))
* **deps:** update dependency ee.schimke.composeai:rc-players-bom to v2.1.4 ([#1384](https://github.com/yschimke/compose-preview-server/issues/1384)) ([3c945e2](https://github.com/yschimke/compose-preview-server/commit/3c945e247570dfbb71930605f68abfbed3011db5))
* draw Wear widget design cards in the squircle device host ([#1380](https://github.com/yschimke/compose-preview-server/issues/1380)) ([2830a0c](https://github.com/yschimke/compose-preview-server/commit/2830a0c4be4d29410b50ce85ca6155bece0a568a))

## [3.103.0](https://github.com/yschimke/compose-preview-server/compare/v3.102.0...v3.103.0) (2026-10-05)


### Features

* **mcp:** restore recent items and render thumbnails ([#1369](https://github.com/yschimke/compose-preview-server/issues/1369)) ([562c381](https://github.com/yschimke/compose-preview-server/commit/562c3818fb8db466e940b8379ac693e35bb1c37f))


### Bug Fixes

* render designs against requested builder checkout ([#1368](https://github.com/yschimke/compose-preview-server/issues/1368)) ([2076ca1](https://github.com/yschimke/compose-preview-server/commit/2076ca1d7544d7f2cdca55fe0037f8cb79b5ad29))
* retry failed hero cache writes and keep recents across project changes ([#1371](https://github.com/yschimke/compose-preview-server/issues/1371)) ([b1e2ba2](https://github.com/yschimke/compose-preview-server/commit/b1e2ba20b85d5737bb3545644cdd04e0009a64e1))
* scope design discovery to the session and route prefixed primary modules ([#1374](https://github.com/yschimke/compose-preview-server/issues/1374)) ([1eda79d](https://github.com/yschimke/compose-preview-server/commit/1eda79db54e1fb0e9331e695170fa6b233a0325f))

## [3.102.0](https://github.com/yschimke/compose-preview-server/compare/v3.101.0...v3.102.0) (2026-10-04)


### Bug Fixes

* **deps:** update dependency ee.schimke.composeai:compose-ai-tools-bom to v2.34.0 ([#1364](https://github.com/yschimke/compose-preview-server/issues/1364)) ([b16e811](https://github.com/yschimke/compose-preview-server/commit/b16e811dd72681a66eef7d587902ffd296d1ef03))
* **deps:** update dependency ee.schimke.composeai:compose-preview-ui-builder-bom to v3.82.0 ([#1365](https://github.com/yschimke/compose-preview-server/issues/1365)) ([7933a74](https://github.com/yschimke/compose-preview-server/commit/7933a74ace8f5469e44fe7edd00f4c0cbd5cc55e))
* **deps:** update dependency ee.schimke.composeai:rc-players-bom to v2.1.3 ([#1363](https://github.com/yschimke/compose-preview-server/issues/1363)) ([b93a155](https://github.com/yschimke/compose-preview-server/commit/b93a155d207e606a45bf4a63d3212695c552b50b))

## [3.101.0](https://github.com/yschimke/compose-preview-server/compare/v3.100.0...v3.101.0) (2026-10-04)


### Features

* **mcp:** share library selection with chat ([#1360](https://github.com/yschimke/compose-preview-server/issues/1360)) ([c5e54fe](https://github.com/yschimke/compose-preview-server/commit/c5e54fe31f98d72c1090c56ab5d5a3bb9ef04ba1))
* **mcp:** surface UI Builder designs from active sessions ([#1356](https://github.com/yschimke/compose-preview-server/issues/1356)) ([7770643](https://github.com/yschimke/compose-preview-server/commit/7770643162f2d436d2df1ceccbd635de713dc492))
* **server:** report MCP agent activity per design ([#1355](https://github.com/yschimke/compose-preview-server/issues/1355)) ([f216bdd](https://github.com/yschimke/compose-preview-server/commit/f216bdd5a86798d64e9fc2bb3218ca611db21e8a))
* **serve:** simplify design card actions ([#1357](https://github.com/yschimke/compose-preview-server/issues/1357)) ([c726c54](https://github.com/yschimke/compose-preview-server/commit/c726c54252ace75005bc4b2ac517b0a063bb5920))
* **ui-builder:** support an optional custom hostname ([#1353](https://github.com/yschimke/compose-preview-server/issues/1353)) ([5269eac](https://github.com/yschimke/compose-preview-server/commit/5269eac793906bb54833cd5c7fc596b2e51dc474))


### Bug Fixes

* compare records with packaged builder capabilities ([#1361](https://github.com/yschimke/compose-preview-server/issues/1361)) ([a50998b](https://github.com/yschimke/compose-preview-server/commit/a50998bf8326ada2500540d1c4831b25f11f6951))
* make design pages content first on mobile ([#1362](https://github.com/yschimke/compose-preview-server/issues/1362)) ([c851e53](https://github.com/yschimke/compose-preview-server/commit/c851e5331d53a2fb70b974f1d2c45287ff18c324))
* **mcp:** recover preview library registrations and retain renders ([#1348](https://github.com/yschimke/compose-preview-server/issues/1348)) ([ba4e7fa](https://github.com/yschimke/compose-preview-server/commit/ba4e7fa94f00b965eabfcfb589d7b7a517a2466e))
* **mcp:** scope design roots and bound discovery ([#1358](https://github.com/yschimke/compose-preview-server/issues/1358)) ([703c351](https://github.com/yschimke/compose-preview-server/commit/703c3512ed960b64f870d864bf2f3cd4b7d61e77))
* **serve:** route module theme renders to bundle-local preview ids ([#1351](https://github.com/yschimke/compose-preview-server/issues/1351)) ([462891a](https://github.com/yschimke/compose-preview-server/commit/462891a6bf2dd29667812022dfe3251635d13c56))
* **serve:** stop the registry sync churning boot-loaded catalogs ([#1352](https://github.com/yschimke/compose-preview-server/issues/1352)) ([cc9d681](https://github.com/yschimke/compose-preview-server/commit/cc9d681aee383c60cec942f01dc27541850cc30a))
* stage foundation record from builder checkout ([#1359](https://github.com/yschimke/compose-preview-server/issues/1359)) ([658dae6](https://github.com/yschimke/compose-preview-server/commit/658dae664cc52baa35bb80c85ce6a3362e9ee558))

## [3.100.0](https://github.com/yschimke/compose-preview-server/compare/v3.99.0...v3.100.0) (2026-10-04)


### Features

* **deploy:** serve imported catalogs from compose-preview-imports-out ([#1345](https://github.com/yschimke/compose-preview-server/issues/1345)) ([80d3abe](https://github.com/yschimke/compose-preview-server/commit/80d3abe032c1f3d02f3ffa55197beef638497257))
* retain catalog heroes and prioritize startup requests ([#1347](https://github.com/yschimke/compose-preview-server/issues/1347)) ([0780923](https://github.com/yschimke/compose-preview-server/commit/0780923d502caa5745e19a5586341c77c98e2424))

## [3.99.0](https://github.com/yschimke/compose-preview-server/compare/v3.98.0...v3.99.0) (2026-10-04)


### Features

* add opt-in Umami analytics and deployment ([#1334](https://github.com/yschimke/compose-preview-server/issues/1334)) ([65c378e](https://github.com/yschimke/compose-preview-server/commit/65c378e5e5b46e4eadfaf9ff3f3910f473d0776a))


### Bug Fixes

* **deps:** compose-preview-daemon 3.14.0 ([#1343](https://github.com/yschimke/compose-preview-server/issues/1343)) ([ab74cb2](https://github.com/yschimke/compose-preview-server/commit/ab74cb290a27340bb3884a6642b86973d8c53427))
* **mcp:** smoke-run failures from Claude Code, Antigravity and Codex ([#1340](https://github.com/yschimke/compose-preview-server/issues/1340)) ([ab7c896](https://github.com/yschimke/compose-preview-server/commit/ab7c896a39f832d7cad889391808d31308b3f4b0))
* **serve:** answer the Google font route's 404s CORS-open ([#1341](https://github.com/yschimke/compose-preview-server/issues/1341)) ([7c95863](https://github.com/yschimke/compose-preview-server/commit/7c958637b9b94f290d244cd44b6ba383d36103d5))
* **serve:** keep the operator's default visibility when a create omits one ([#1337](https://github.com/yschimke/compose-preview-server/issues/1337)) ([e54dac1](https://github.com/yschimke/compose-preview-server/commit/e54dac1321b134c2a70a9ae2788a77a10fdd99ab))
* **serve:** leave the baseline column out of a compare strip with nothing to compare against ([#1344](https://github.com/yschimke/compose-preview-server/issues/1344)) ([b0d6a96](https://github.com/yschimke/compose-preview-server/commit/b0d6a965cc6cc5d57af797a0455c42845c0dec7e))


### Performance Improvements

* **mcp:** start one module of one build, not everything in reach ([#1342](https://github.com/yschimke/compose-preview-server/issues/1342)) ([47ffdc9](https://github.com/yschimke/compose-preview-server/commit/47ffdc9dc0db0b1e4a1e63a4858e3050c329d078))

## [3.98.0](https://github.com/yschimke/compose-preview-server/compare/v3.97.0...v3.98.0) (2026-10-03)


### Features

* expose private and public read-only design modes ([#1335](https://github.com/yschimke/compose-preview-server/issues/1335)) ([7293338](https://github.com/yschimke/compose-preview-server/commit/7293338efb802b73e659042c97eb99f96b99a587))


### Bug Fixes

* **deps:** compose-ai-tools 2.33.0, and back on compose-ui-builder's fonts constant ([#1336](https://github.com/yschimke/compose-preview-server/issues/1336)) ([b232981](https://github.com/yschimke/compose-preview-server/commit/b2329811cadf2944c566f4b7871ab139a73f71d5))
* **deps:** compose-ui-builder 3.79.0 ([#1333](https://github.com/yschimke/compose-preview-server/issues/1333)) ([6a3ce66](https://github.com/yschimke/compose-preview-server/commit/6a3ce666ddc81f951af61414c11dab2bf12efa4d))
* **deps:** compose-ui-builder 3.80.0 ([#1338](https://github.com/yschimke/compose-preview-server/issues/1338)) ([002e1cc](https://github.com/yschimke/compose-preview-server/commit/002e1cc5e7948b3d568f740a70296cbe8ef3357b))
* **push:** open the thread in a new window when an open tab can't be navigated ([#1329](https://github.com/yschimke/compose-preview-server/issues/1329)) ([7a4db39](https://github.com/yschimke/compose-preview-server/commit/7a4db39f64a75115383a8de05c7015f761fc7b8b))
* **ui-builder:** spell out the fonts-directory property so main compiles on ui-builder 3.78.0 ([#1332](https://github.com/yschimke/compose-preview-server/issues/1332)) ([999521c](https://github.com/yschimke/compose-preview-server/commit/999521c29579e3c66d1c545f4a7f29fb6a9f5596))
* **ui-builder:** thumbnails and PNG exports draw a design's typefaces ([#1326](https://github.com/yschimke/compose-preview-server/issues/1326)) ([67bbbcf](https://github.com/yschimke/compose-preview-server/commit/67bbbcf06c08f30fd8b9121e21070f2ff3ea5cfb))


### Performance Improvements

* **serve:** remember pinned "not found" answers for a day ([#1328](https://github.com/yschimke/compose-preview-server/issues/1328)) ([006ad98](https://github.com/yschimke/compose-preview-server/commit/006ad983ce560ae16591822dbc541a1932478131))

## [3.97.0](https://github.com/yschimke/compose-preview-server/compare/v3.96.0...v3.97.0) (2026-10-03)


### Features

* **serve:** monochrome notification badge for Web Push ([#1319](https://github.com/yschimke/compose-preview-server/issues/1319)) ([c814c42](https://github.com/yschimke/compose-preview-server/commit/c814c42c1662439e5442a6312489c4a44df51c17))


### Bug Fixes

* **deps:** compose-ai-tools 2.32.4 ([#1322](https://github.com/yschimke/compose-preview-server/issues/1322)) ([be3b2a5](https://github.com/yschimke/compose-preview-server/commit/be3b2a51756b2244ade901ad7af9afc23e454953))
* **deps:** update dependency ee.schimke.composeai:compose-ai-tools-bom to v2.32.2 ([#1320](https://github.com/yschimke/compose-preview-server/issues/1320)) ([40ab94f](https://github.com/yschimke/compose-preview-server/commit/40ab94f7fa0e8482b09416f47a80a669918720c3))
* **deps:** update dependency ee.schimke.composeai:rc-players-bom to v2.1.0 ([#1321](https://github.com/yschimke/compose-preview-server/issues/1321)) ([84086c4](https://github.com/yschimke/compose-preview-server/commit/84086c40797d713f46837630ff05df8a1bfc351d))
* **serve:** keep loading catalogs on the front page after a restart ([#1323](https://github.com/yschimke/compose-preview-server/issues/1323)) ([2fa27d2](https://github.com/yschimke/compose-preview-server/commit/2fa27d2172b43e88c6e660d03a78c6dd72a08afa))

## [3.96.0](https://github.com/yschimke/compose-preview-server/compare/v3.95.0...v3.96.0) (2026-10-03)


### Features

* **deploy:** run the public playground in its own container ([#1316](https://github.com/yschimke/compose-preview-server/issues/1316)) ([b9114c5](https://github.com/yschimke/compose-preview-server/commit/b9114c5298c731c7294e800ba54a8813ec3e33b5))


### Bug Fixes

* **deps:** compose-ui-builder 3.78.0 ([#1317](https://github.com/yschimke/compose-preview-server/issues/1317)) ([ff3cc64](https://github.com/yschimke/compose-preview-server/commit/ff3cc643649b65c3a65a610b158cccbeb778c87f))
* **serve:** keep catalog landings off the daemon and off repeated PNG decodes ([#1314](https://github.com/yschimke/compose-preview-server/issues/1314)) ([ea73aa5](https://github.com/yschimke/compose-preview-server/commit/ea73aa5ab47e5587f181b37297d2b5a660877a5e))

## [3.95.0](https://github.com/yschimke/compose-preview-server/compare/v3.94.0...v3.95.0) (2026-10-03)


### Features

* **serve:** split the compile engine from the public playground ([#1312](https://github.com/yschimke/compose-preview-server/issues/1312)) ([7fce9c1](https://github.com/yschimke/compose-preview-server/commit/7fce9c12a4fa072df8c27938aff61ccf982f2d4c))
* **serve:** Web Push notifications for replies, mentions and review decisions ([#1306](https://github.com/yschimke/compose-preview-server/issues/1306)) ([fb34af5](https://github.com/yschimke/compose-preview-server/commit/fb34af577c7f82aad348a57ff8c6b7da60923f4d))
* **ui-builder:** export a themed m3/surface's theme through the server ([#1303](https://github.com/yschimke/compose-preview-server/issues/1303)) ([dda1d3f](https://github.com/yschimke/compose-preview-server/commit/dda1d3fadae2fde17a8aefc100932274707c8e9f))


### Bug Fixes

* **deps:** compose-preview-daemon 3.13.1 ([#1311](https://github.com/yschimke/compose-preview-server/issues/1311)) ([e63f172](https://github.com/yschimke/compose-preview-server/commit/e63f1720adc51f36e81c655ebe21dca86b2c3665))
* **serve:** resume a suspended session without holding the registry lock ([#1313](https://github.com/yschimke/compose-preview-server/issues/1313)) ([21c48c7](https://github.com/yschimke/compose-preview-server/commit/21c48c752583b91dd6085341c395562168e4afc6))

## [3.94.0](https://github.com/yschimke/compose-preview-server/compare/v3.93.0...v3.94.0) (2026-10-03)


### Features

* **serve:** offer the cmp-android player where the bundle carries it, and make the default player configurable ([#1304](https://github.com/yschimke/compose-preview-server/issues/1304)) ([d52a80a](https://github.com/yschimke/compose-preview-server/commit/d52a80aaf2405c9b0908b5130e58d8baf433c8a1))


### Bug Fixes

* **deps:** compose-ui-builder 3.76.0 ([#1307](https://github.com/yschimke/compose-preview-server/issues/1307)) ([1fe926a](https://github.com/yschimke/compose-preview-server/commit/1fe926a7048ff779bc14620bc00fc9810e3bfb09))
* **serve:** ship the cmp-jvm lane's fonts so google:Roboto Flex resolves on a server install ([#1302](https://github.com/yschimke/compose-preview-server/issues/1302)) ([8c862b2](https://github.com/yschimke/compose-preview-server/commit/8c862b2e3b1530f7cff35ff9601ec03293026390))

## [3.93.0](https://github.com/yschimke/compose-preview-server/compare/v3.92.0...v3.93.0) (2026-10-03)


### Features

* **serve:** mobile web — richer manifest, share target, UI-builder worker hosting, phone CSS, Web Share, LAN QR ([#1300](https://github.com/yschimke/compose-preview-server/issues/1300)) ([d0241f6](https://github.com/yschimke/compose-preview-server/commit/d0241f63aefd585fa9f9e149b635ba604bc9e4c4))
* **serve:** serve Google Fonts families to the UI builder by name ([#1296](https://github.com/yschimke/compose-preview-server/issues/1296)) ([ff54ab1](https://github.com/yschimke/compose-preview-server/commit/ff54ab17ff8e917ab55bdb2df1c273d074eda4f1))


### Bug Fixes

* **deps:** compose-ai-tools 2.32.2 and compose-preview-daemon 3.13.0 ([#1301](https://github.com/yschimke/compose-preview-server/issues/1301)) ([9a4d4d3](https://github.com/yschimke/compose-preview-server/commit/9a4d4d3b5e70828311ad37922c88ef0ad2f53e21))
* **deps:** update ui-builder to 3.73.0 and remotecompose-json to 2.31.0 ([#1294](https://github.com/yschimke/compose-preview-server/issues/1294)) ([54b11e6](https://github.com/yschimke/compose-preview-server/commit/54b11e60fed293cab37e8f6bea2b61bee7599bd4))
* **serve:** resolve ServeGoogleFonts.ROUTE in the reserved-routes scan ([#1298](https://github.com/yschimke/compose-preview-server/issues/1298)) ([3a37e84](https://github.com/yschimke/compose-preview-server/commit/3a37e84402eb61280b25ff9cb2ce38a6c0cdc06e))
* **ui-builder:** refuse a bare Wear root on the native lane with the wrap-it-in-a-screen sentence ([#1297](https://github.com/yschimke/compose-preview-server/issues/1297)) ([b62007d](https://github.com/yschimke/compose-preview-server/commit/b62007de273c0f3fddf67cd210edb172c31791ce))

## [3.92.0](https://github.com/yschimke/compose-preview-server/compare/v3.91.0...v3.92.0) (2026-10-02)


### Features

* **deploy:** serve remote-m3 from yschimke/remote-m3-catalog-out ([#1282](https://github.com/yschimke/compose-preview-server/issues/1282)) ([7dbf200](https://github.com/yschimke/compose-preview-server/commit/7dbf2007b1dfadb0d3318c4166ecb1612776bd90))
* **mcp-app:** Actual size toggle when the frame shrinks the preview ([#1285](https://github.com/yschimke/compose-preview-server/issues/1285)) ([1830529](https://github.com/yschimke/compose-preview-server/commit/1830529ac1185bdb39f694ccfb4b3e51b8ecee0d))
* **mcp:** compare and pick design branches (explore alternatives) ([#1273](https://github.com/yschimke/compose-preview-server/issues/1273)) ([178d3c8](https://github.com/yschimke/compose-preview-server/commit/178d3c82fa4ed942823094152e857483c9c6269c))
* **serve:** move the front door's UI Builder action from every card into the header ([#1280](https://github.com/yschimke/compose-preview-server/issues/1280)) ([591d94b](https://github.com/yschimke/compose-preview-server/commit/591d94bfd5b0015833d2631a47781d60e5ef65b9))
* **ui-builder:** publish components to a host-held project library ([#1276](https://github.com/yschimke/compose-preview-server/issues/1276)) ([bbda1df](https://github.com/yschimke/compose-preview-server/commit/bbda1dfb877c095b4d9eded1d390d47d438c910a))
* **ui-builder:** pull a host-held component into the project repository ([#1288](https://github.com/yschimke/compose-preview-server/issues/1288)) ([242eada](https://github.com/yschimke/compose-preview-server/commit/242eada2836ab0b9328a0fe2118237cb6cebaba4))


### Bug Fixes

* **catalog:** resolve a function-name display.hero through image daemon ids ([#1284](https://github.com/yschimke/compose-preview-server/issues/1284)) ([561c372](https://github.com/yschimke/compose-preview-server/commit/561c3727bea5c4a0f5a5c77cbf01928a8819e36c))
* **ci:** skip the release PR pass while a release is in flight ([#1281](https://github.com/yschimke/compose-preview-server/issues/1281)) ([cef06b9](https://github.com/yschimke/compose-preview-server/commit/cef06b965199f68ec530765bfb47834122bef6e3))
* **deps:** bump compose-preview-daemon to 3.12.0 ([#1287](https://github.com/yschimke/compose-preview-server/issues/1287)) ([b8edb85](https://github.com/yschimke/compose-preview-server/commit/b8edb851d4f76051a66b261c474b3e84b5a14bf0))
* **deps:** compose-ai-tools 2.32.1 with the renamed Remote Compose player constants ([#1293](https://github.com/yschimke/compose-preview-server/issues/1293)) ([96f4bdc](https://github.com/yschimke/compose-preview-server/commit/96f4bdc380f02c90f2f01e893654b97f897876b9))
* **deps:** update dependency ee.schimke.composeai:compose-preview-contracts-bom to v3.16.0 ([#1291](https://github.com/yschimke/compose-preview-server/issues/1291)) ([aeec97c](https://github.com/yschimke/compose-preview-server/commit/aeec97c4418291194b7967f31f0e576f59614f36))
* **deps:** update dependency ee.schimke.composeai:rc-player-compose to v2.0.4 ([#1289](https://github.com/yschimke/compose-preview-server/issues/1289)) ([f5e1530](https://github.com/yschimke/compose-preview-server/commit/f5e1530f08ccaeb6fbc073a5cf8b6a50599cd7bc))
* **deps:** update design-parity packages to v1.3.0 ([#1292](https://github.com/yschimke/compose-preview-server/issues/1292)) ([ffc3737](https://github.com/yschimke/compose-preview-server/commit/ffc37370a6fd7a2373c14deb16b4c139732aced2))
* **mcp:** Codex chooser, viewer and status fixes from the compose-ag-plugin[#76](https://github.com/yschimke/compose-preview-server/issues/76) smoke run ([#1286](https://github.com/yschimke/compose-preview-server/issues/1286)) ([cdaf9d6](https://github.com/yschimke/compose-preview-server/commit/cdaf9d64b3c73c952d34ef09fb55351c42ab718e))
* **mcp:** number contact-sheet tiles in a caption strip, not over the picture ([#1275](https://github.com/yschimke/compose-preview-server/issues/1275)) ([bef654e](https://github.com/yschimke/compose-preview-server/commit/bef654e3d81501976d41b9c6bf0e1e4af3c6c870))
* **mcp:** refuse knob overrides a preview does not declare, or of the wrong type ([#1278](https://github.com/yschimke/compose-preview-server/issues/1278)) ([c4f2f6a](https://github.com/yschimke/compose-preview-server/commit/c4f2f6a1b9cba0f914e8a53a3c5d536bc14fa3ef))
* **viewer:** name Remote Compose players by implementation; cmp-android is the CMP player ([#1283](https://github.com/yschimke/compose-preview-server/issues/1283)) ([be7d47e](https://github.com/yschimke/compose-preview-server/commit/be7d47e86f4f1dafbc7f59259ff92034bb08b84b))
* **web:** never upscale a front-door hero past its own pixels ([#1279](https://github.com/yschimke/compose-preview-server/issues/1279)) ([4cb72b4](https://github.com/yschimke/compose-preview-server/commit/4cb72b4fbbf202ff4d3de4828d8ff50fc9496c5a))

## [3.91.0](https://github.com/yschimke/compose-preview-server/compare/v3.90.0...v3.91.0) (2026-10-01)


### Features

* adopt UI Builder 3.71.0 — design branch MCP tools and the focused editor layout setting ([#1268](https://github.com/yschimke/compose-preview-server/issues/1268)) ([4aa2f05](https://github.com/yschimke/compose-preview-server/commit/4aa2f050ccf210852e5b371595b3da08b8ddb251))
* **mcp:** attach and measure a UI-builder reference over MCP and the CLI ([#1271](https://github.com/yschimke/compose-preview-server/issues/1271)) ([d350893](https://github.com/yschimke/compose-preview-server/commit/d350893b8df922883e2fa7dd3b2fbc865825f4c4))


### Bug Fixes

* **catalog-mcp:** say when catalogs are still loading, page catalog_list_previews, and serve published snapshots without a live grant ([#1267](https://github.com/yschimke/compose-preview-server/issues/1267)) ([dfa556d](https://github.com/yschimke/compose-preview-server/commit/dfa556dd9f53453c033aa5edacc5407a4c4bb6ea))
* **deps:** update rc-players to 2.0.4 ([#1272](https://github.com/yschimke/compose-preview-server/issues/1272)) ([c571bb7](https://github.com/yschimke/compose-preview-server/commit/c571bb7e526b1ab14ad11b8e98e5802d10b994de))
* **deps:** update the UI builder to 3.71.0 ([#1269](https://github.com/yschimke/compose-preview-server/issues/1269)) ([96c2c83](https://github.com/yschimke/compose-preview-server/commit/96c2c8349e50da73e39748a4e18d87b61fabf48a))

## [3.90.0](https://github.com/yschimke/compose-preview-server/compare/v3.89.0...v3.90.0) (2026-10-01)


### Features

* **mcp:** chat-surface fallbacks — https image links, contact sheets, Slack thread links, webhook rate limit ([#1258](https://github.com/yschimke/compose-preview-server/issues/1258)) ([1cf7683](https://github.com/yschimke/compose-preview-server/commit/1cf7683b639a65d101fc59524ecc11bdead2e00c))
* **mcp:** check designs, render device grids, await review decisions, link designs to PRs ([#1260](https://github.com/yschimke/compose-preview-server/issues/1260)) ([de1b054](https://github.com/yschimke/compose-preview-server/commit/de1b0544d14f20c6d19a974fc4b5dbaf4b043d9e))
* **mcp:** design history tools — diff, revisions, restore, fork with ancestry ([#1259](https://github.com/yschimke/compose-preview-server/issues/1259)) ([d39052f](https://github.com/yschimke/compose-preview-server/commit/d39052fd83318606e4afecae582a27c81c361492))
* **mcp:** design_open opens .uid designs in the UI Builder MCP App ([#1252](https://github.com/yschimke/compose-preview-server/issues/1252)) ([044ba1d](https://github.com/yschimke/compose-preview-server/commit/044ba1d9e7ce9fd095937847be165f368a9a409b))
* **mcp:** require the daemon's per-render work trace in the edit loop ([#1257](https://github.com/yschimke/compose-preview-server/issues/1257)) ([7c5d18d](https://github.com/yschimke/compose-preview-server/commit/7c5d18dcec23d3bac2f63e5b9f22b703a631149e))
* **mcp:** thumbnail pickers for visual choices (OpenAI form elicitation) ([#1253](https://github.com/yschimke/compose-preview-server/issues/1253)) ([2bfb3a2](https://github.com/yschimke/compose-preview-server/commit/2bfb3a28d27690a6d26820f93fa7f7f1dd3a07d3))
* **webhook:** post design forks, review decisions and implementation changes ([#1264](https://github.com/yschimke/compose-preview-server/issues/1264)) ([fb58ea5](https://github.com/yschimke/compose-preview-server/commit/fb58ea55827c1001120d09bbdeebe86c16cef227))


### Bug Fixes

* **catalog-mcp:** bound catalog_library and validate arguments before the grant ([#1250](https://github.com/yschimke/compose-preview-server/issues/1250)) ([922ba1a](https://github.com/yschimke/compose-preview-server/commit/922ba1aa96b63bdef1d6139eb54704077d1d1eaa))
* **deps:** update rc-players to v2.0.2 ([#1249](https://github.com/yschimke/compose-preview-server/issues/1249)) ([23b444a](https://github.com/yschimke/compose-preview-server/commit/23b444a2e09ba04104127825dda61dfef57f9256))
* **mcp:** recover from rejected renders, rediscover new previews, and bootstrap via the CLI ([#1251](https://github.com/yschimke/compose-preview-server/issues/1251)) ([1418d86](https://github.com/yschimke/compose-preview-server/commit/1418d86337c7abeadd6e636fd72ecee43e210654))
* **mcp:** render the first match when the variant chooser is cancelled, and infer notify_file_changed's workspace ([#1263](https://github.com/yschimke/compose-preview-server/issues/1263)) ([9bd1bfb](https://github.com/yschimke/compose-preview-server/commit/9bd1bfb999276e93b2947eee732918fc9422cf33))
* **serve:** route a Remote Compose playerId to a real render ([#1261](https://github.com/yschimke/compose-preview-server/issues/1261)) ([a8d77b4](https://github.com/yschimke/compose-preview-server/commit/a8d77b4a2a13ebec0e9ac48fed126c7ebefc6013))

## [3.89.0](https://github.com/yschimke/compose-preview-server/compare/v3.88.0...v3.89.0) (2026-09-30)


### Features

* **mcp-app:** render A2UI in the viewer, take designUrl in review-design ([#1233](https://github.com/yschimke/compose-preview-server/issues/1233)) ([6e1dfa8](https://github.com/yschimke/compose-preview-server/commit/6e1dfa88c7433697fa123ea11a1c87b124eeb944))
* **mcp:** .rc Remote Compose file viewer (OpenAI file entrypoint) ([#1244](https://github.com/yschimke/compose-preview-server/issues/1244)) ([1b5fccf](https://github.com/yschimke/compose-preview-server/commit/1b5fccf37d2957086596adf60c6a4b1154539663))
* **mcp:** add ui_builder_view, the editor canvas as a person sees it ([#1232](https://github.com/yschimke/compose-preview-server/issues/1232)) ([fdae81e](https://github.com/yschimke/compose-preview-server/commit/fdae81e32a099e3ce173716b74c93f65267e2ee1))
* **mcp:** OpenAI MCP Extensions entrypoint plumbing and opt-in probe ([#1243](https://github.com/yschimke/compose-preview-server/issues/1243)) ([b796bce](https://github.com/yschimke/compose-preview-server/commit/b796bcefb5b6dfad2f040f6c743cab27aef9fd5d))
* **mcp:** per-client defaults and instructions, and opt in to semantics on demand ([#1231](https://github.com/yschimke/compose-preview-server/issues/1231)) ([6c9a811](https://github.com/yschimke/compose-preview-server/commit/6c9a8119c7fc8a5fe1b4994c5fc4cad78755455e))
* **mcp:** request-scoped elicitation transport, and the R3 home decisions as forms ([#1152](https://github.com/yschimke/compose-preview-server/issues/1152)) ([3b7c917](https://github.com/yschimke/compose-preview-server/commit/3b7c91737b94159d295895cc5c29cb21794f2439))
* **mcp:** return a fetchable signed https PNG URL from catalog_render_preview ([#1228](https://github.com/yschimke/compose-preview-server/issues/1228)) ([40b1863](https://github.com/yschimke/compose-preview-server/commit/40b1863e9cda542e8dcec3bb090701a3f773c372))
* **mcp:** sidebar library apps with deep links, and structured settings ([#1246](https://github.com/yschimke/compose-preview-server/issues/1246)) ([05f56a0](https://github.com/yschimke/compose-preview-server/commit/05f56a094a4829ceb22129c1ba7a04dedcc2e641))
* **mcp:** thread Previews tab with point-at context, and composer @-mentions ([#1245](https://github.com/yschimke/compose-preview-server/issues/1245)) ([e12143b](https://github.com/yschimke/compose-preview-server/commit/e12143bffa7dbe7e09dfdf2f33e35155edfb60bf))
* **mcp:** ui_builder_validate, published UI-builder schemas, R3/R4 hints ([#1234](https://github.com/yschimke/compose-preview-server/issues/1234)) ([e105985](https://github.com/yschimke/compose-preview-server/commit/e10598525c037aa8724625a31fa3f4c165386b3f))


### Bug Fixes

* **deps:** update the UI builder to 3.69.0 ([#1230](https://github.com/yschimke/compose-preview-server/issues/1230)) ([52013e8](https://github.com/yschimke/compose-preview-server/commit/52013e8f90882bfbb98c57d060abb1e0911dbcbd))

## [3.88.0](https://github.com/yschimke/compose-preview-server/compare/v3.87.0...v3.88.0) (2026-09-30)


### ⚠ BREAKING CHANGES

* **mcp:** prefix the hosted catalog's data tools with catalog_ ([#1225](https://github.com/yschimke/compose-preview-server/issues/1225))

### Features

* **mcp:** add ui_builder_search_components for targeted catalog lookup ([#1222](https://github.com/yschimke/compose-preview-server/issues/1222)) ([0b4b16a](https://github.com/yschimke/compose-preview-server/commit/0b4b16a7e0f2768a2e3eadd8d02b18619afc5f9b))
* **mcp:** prefix the hosted catalog's data tools with catalog_ ([#1225](https://github.com/yschimke/compose-preview-server/issues/1225)) ([bdf15d3](https://github.com/yschimke/compose-preview-server/commit/bdf15d3837fb8bc9ddb2d5c599eb168cdfbad4c4))
* **serve:** --github-auth-open-ui-builder lets any signed-in member edit designs ([#1227](https://github.com/yschimke/compose-preview-server/issues/1227)) ([a96840b](https://github.com/yschimke/compose-preview-server/commit/a96840baef067f6647589861ec0f2b7b466f192c))


### Bug Fixes

* **mcp:** follow-ups to the auto-registration, grid and call-budget changes ([#1223](https://github.com/yschimke/compose-preview-server/issues/1223)) ([f8dc2bd](https://github.com/yschimke/compose-preview-server/commit/f8dc2bd97d7c5088dd4a3e6deccfe4deffe4e37f))

## [3.87.0](https://github.com/yschimke/compose-preview-server/compare/v3.86.0...v3.87.0) (2026-09-29)


### Features

* **ui-builder:** identity reports write access and where to sign in ([#1217](https://github.com/yschimke/compose-preview-server/issues/1217)) ([9da060d](https://github.com/yschimke/compose-preview-server/commit/9da060d7924bfaae5594066c69f444fdee2f10d8))


### Bug Fixes

* **deps:** update rc-players to v2 ([#1216](https://github.com/yschimke/compose-preview-server/issues/1216)) ([3003869](https://github.com/yschimke/compose-preview-server/commit/3003869f809bb6e998ba163464da8a6383699a48))
* **deps:** update the UI builder to 3.68.0 ([#1219](https://github.com/yschimke/compose-preview-server/issues/1219)) ([9131ed3](https://github.com/yschimke/compose-preview-server/commit/9131ed3c57a5532776b549a2ea715d0a3434d7e4))

## [3.86.0](https://github.com/yschimke/compose-preview-server/compare/v3.85.0...v3.86.0) (2026-09-28)


### Features

* **mcp:** warm the project's daemon on register_project ([#1214](https://github.com/yschimke/compose-preview-server/issues/1214)) ([c14063a](https://github.com/yschimke/compose-preview-server/commit/c14063a36e8c02b2e9839f9cd979d64ef228092c))

## [3.85.0](https://github.com/yschimke/compose-preview-server/compare/v3.84.0...v3.85.0) (2026-09-28)


### Bug Fixes

* **mcp:** enable the a11y and layout extensions render_preview details need ([#1212](https://github.com/yschimke/compose-preview-server/issues/1212)) ([0e34a29](https://github.com/yschimke/compose-preview-server/commit/0e34a2948410ac1bb306c32dcd5d470bb96fd154))
* **mcp:** never fake a preview render with a hand-built mock ([#1209](https://github.com/yschimke/compose-preview-server/issues/1209)) ([49c2f2a](https://github.com/yschimke/compose-preview-server/commit/49c2f2a1c705f451ba276c1e67d4f225b65c2e2b))
* **mcp:** return a pending result before the client timeout on cold renders ([#1210](https://github.com/yschimke/compose-preview-server/issues/1210)) ([e8f7834](https://github.com/yschimke/compose-preview-server/commit/e8f783499ce329bedc715f1388166bc4cf7bc900))
* **viewer:** fit previews to the host container height ([#1211](https://github.com/yschimke/compose-preview-server/issues/1211)) ([2ee8cec](https://github.com/yschimke/compose-preview-server/commit/2ee8cec7dcfa0fd06b3e1cf369e2489e7d793404))

## [3.84.0](https://github.com/yschimke/compose-preview-server/compare/v3.83.0...v3.84.0) (2026-09-28)


### Bug Fixes

* **ci:** pin the edit-loop fixture's Compose BOM and keep Renovate out of it ([#1208](https://github.com/yschimke/compose-preview-server/issues/1208)) ([4687ad5](https://github.com/yschimke/compose-preview-server/commit/4687ad504cb3e025d21c3c6b01af55c5a623fbbc))
* **deps:** update compose-ai-tools ([#1202](https://github.com/yschimke/compose-preview-server/issues/1202)) ([499bcc7](https://github.com/yschimke/compose-preview-server/commit/499bcc7ccc383f5847a92aa91789cb821eb3ce08))
* **deps:** update dependency androidx.compose:compose-bom to v2026.09.00 ([#1204](https://github.com/yschimke/compose-preview-server/issues/1204)) ([8ccb5d0](https://github.com/yschimke/compose-preview-server/commit/8ccb5d0dcc4fa07e200eef856b398bbd096a59ce))
* **deps:** update design-parity packages to v1.2.0 ([#1205](https://github.com/yschimke/compose-preview-server/issues/1205)) ([22f07bd](https://github.com/yschimke/compose-preview-server/commit/22f07bdc61ac64e2e691b5b72c170ed8641dd969))
* **deps:** update rc-players to v1.75.0 ([#1206](https://github.com/yschimke/compose-preview-server/issues/1206)) ([f7c4d64](https://github.com/yschimke/compose-preview-server/commit/f7c4d64f9fdb1952dd386b32dcff8bbe203b8d3e))

## [3.83.0](https://github.com/yschimke/compose-preview-server/compare/v3.82.0...v3.83.0) (2026-09-27)


### Features

* **mcp:** render several preview matches as a grid and size the model's image ([#1199](https://github.com/yschimke/compose-preview-server/issues/1199)) ([a02606a](https://github.com/yschimke/compose-preview-server/commit/a02606a8826bbc866f4d0a618d0816e02b0569b7))


### Performance Improvements

* **mcp:** make the in-process compile opt-in until it beats Gradle ([#1200](https://github.com/yschimke/compose-preview-server/issues/1200)) ([8f70404](https://github.com/yschimke/compose-preview-server/commit/8f70404938567960a07a5099b8f4feaf3c5bed4d))

## [3.82.0](https://github.com/yschimke/compose-preview-server/compare/v3.81.0...v3.82.0) (2026-09-27)


### Bug Fixes

* **mcp:** clear error state in the viewer and suggestions on preview misses ([#1195](https://github.com/yschimke/compose-preview-server/issues/1195)) ([5cfcab0](https://github.com/yschimke/compose-preview-server/commit/5cfcab0c1b97c2dd8fb9445d1674d4381c827094))
* **mcp:** recompile on render when sources changed ([#1186](https://github.com/yschimke/compose-preview-server/issues/1186)) ([0647918](https://github.com/yschimke/compose-preview-server/commit/064791853e4e3043108a1e52bca6e016c242106f))
* **mcp:** render_matrix resolves multipreview names and renders their variants ([#1198](https://github.com/yschimke/compose-preview-server/issues/1198)) ([989467c](https://github.com/yschimke/compose-preview-server/commit/989467c3e0ba9846e1385581994427a0003f7605))


### Performance Improvements

* **mcp:** compile Kotlin edits in the daemon before falling back to Gradle ([#1197](https://github.com/yschimke/compose-preview-server/issues/1197)) ([5988c36](https://github.com/yschimke/compose-preview-server/commit/5988c36d788e2dd2ee7ab54ec340db535f7a66ae))

## [3.81.0](https://github.com/yschimke/compose-preview-server/compare/v3.80.0...v3.81.0) (2026-09-27)


### Features

* **mcp:** find, register and prepare any project automatically ([#1191](https://github.com/yschimke/compose-preview-server/issues/1191)) ([53b901e](https://github.com/yschimke/compose-preview-server/commit/53b901e6a82f7e1d7e3cc58aa5c48a746d376783))


### Bug Fixes

* **deps:** update the preview daemon to 3.9.1 ([#1193](https://github.com/yschimke/compose-preview-server/issues/1193)) ([4a3ff28](https://github.com/yschimke/compose-preview-server/commit/4a3ff2802d03a10ec0883d2f4a029c9f3cc37d52))
* **deps:** update the UI builder to 3.66.0 ([#1192](https://github.com/yschimke/compose-preview-server/issues/1192)) ([f852869](https://github.com/yschimke/compose-preview-server/commit/f852869ea7de75b0aafd5b546f0f336c7eb07594))
* **mcp-app:** reserve only the header and toolbar when fitting the image ([#1190](https://github.com/yschimke/compose-preview-server/issues/1190)) ([8d2c7da](https://github.com/yschimke/compose-preview-server/commit/8d2c7dae2b31c11847c9cb162e8bf680dca6ffe7))

## [3.80.0](https://github.com/yschimke/compose-preview-server/compare/v3.79.0...v3.80.0) (2026-09-27)


### Bug Fixes

* **mcp-app:** fit the whole preview in the host frame ([#1187](https://github.com/yschimke/compose-preview-server/issues/1187)) ([56bb6b2](https://github.com/yschimke/compose-preview-server/commit/56bb6b2bedb507c08d4956dc22282ff617dd5106))
* **mcp:** keep workspace registrations consistent across failures and restarts ([#1188](https://github.com/yschimke/compose-preview-server/issues/1188)) ([122bdff](https://github.com/yschimke/compose-preview-server/commit/122bdff1807783b23aa718f7c2851c93cc5bd34a))
* **mcp:** report the release version in serverInfo ([#1183](https://github.com/yschimke/compose-preview-server/issues/1183)) ([4403858](https://github.com/yschimke/compose-preview-server/commit/4403858bd409b8f5e02aab6a240c2ec0266c911c))
* **serve:** answer a refused PUT create with its own status, not 412 ([#1182](https://github.com/yschimke/compose-preview-server/issues/1182)) ([845f033](https://github.com/yschimke/compose-preview-server/commit/845f033eb92acacc9c00c73b85449205d3fbb343))

## [3.79.0](https://github.com/yschimke/compose-preview-server/compare/v3.78.0...v3.79.0) (2026-09-27)


### Features

* **mcp-app:** live viewer actions over the MCP Apps bridge ([#1177](https://github.com/yschimke/compose-preview-server/issues/1177)) ([eaac172](https://github.com/yschimke/compose-preview-server/commit/eaac172e6972b4cc47e3317f89ff336179118363))
* **mcp:** elicitation and prompts with text fallbacks ([#1179](https://github.com/yschimke/compose-preview-server/issues/1179)) ([a6f72eb](https://github.com/yschimke/compose-preview-server/commit/a6f72eb7f54b75e8774babad9a022ed399ada95d))
* **mcp:** opt-in a11y and layout details in the render card ([#1175](https://github.com/yschimke/compose-preview-server/issues/1175)) ([8a1ee2f](https://github.com/yschimke/compose-preview-server/commit/8a1ee2fc488cef1c1d4e474d5357b679f39ae210))


### Bug Fixes

* **mcp:** recompile CLI-injected projects through the CLI's init script ([#1178](https://github.com/yschimke/compose-preview-server/issues/1178)) ([5a98bea](https://github.com/yschimke/compose-preview-server/commit/5a98bea257a80e16c5b2ba40392258f831a78b98))
* **mcp:** recompile edited sources before the daemon swaps classes ([#1171](https://github.com/yschimke/compose-preview-server/issues/1171)) ([c1f58bf](https://github.com/yschimke/compose-preview-server/commit/c1f58bfc19538dde80092fc35a14132ae57f396f))
* **serve:** fail fast when list_previews has no catalog ([#1176](https://github.com/yschimke/compose-preview-server/issues/1176)) ([b0a72da](https://github.com/yschimke/compose-preview-server/commit/b0a72dae4d3eeb5599761df2a5bdb663b6dff665)), closes [#1162](https://github.com/yschimke/compose-preview-server/issues/1162)
* **serve:** report a refused design create instead of redirecting to it ([#1180](https://github.com/yschimke/compose-preview-server/issues/1180)) ([73b6727](https://github.com/yschimke/compose-preview-server/commit/73b6727124a1bbfa6a2f91b3d782611f667cf43b))

## [3.78.0](https://github.com/yschimke/compose-preview-server/compare/v3.77.0...v3.78.0) (2026-09-27)


### Features

* **mcp:** one-call preview render for agents ([#1167](https://github.com/yschimke/compose-preview-server/issues/1167)) ([a7db054](https://github.com/yschimke/compose-preview-server/commit/a7db05424559ab0956a7db713f0fb58ab2d2b26c))

## [3.77.0](https://github.com/yschimke/compose-preview-server/compare/v3.76.0...v3.77.0) (2026-09-27)


### Features

* **mcp:** read the viewer's static result from an inline block ([#1161](https://github.com/yschimke/compose-preview-server/issues/1161)) ([1c065b5](https://github.com/yschimke/compose-preview-server/commit/1c065b55ac889d98df155dda0f6e9676327a57b6))

## [3.76.0](https://github.com/yschimke/compose-preview-server/compare/v3.75.0...v3.76.0) (2026-09-27)


### Features

* **ui-builder:** record canonical design homes ([#1157](https://github.com/yschimke/compose-preview-server/issues/1157)) ([47a70b3](https://github.com/yschimke/compose-preview-server/commit/47a70b3265b50065a7308ffdc477f432191a5939))

## [3.75.0](https://github.com/yschimke/compose-preview-server/compare/v3.74.0...v3.75.0) (2026-09-27)


### Features

* **mcp:** add interactive workflow elicitation ([#1128](https://github.com/yschimke/compose-preview-server/issues/1128)) ([127a0f9](https://github.com/yschimke/compose-preview-server/commit/127a0f978a1fe9c1b4a09d275bdcdba3dfd13589))
* **mcp:** add local preview file fallbacks ([#1124](https://github.com/yschimke/compose-preview-server/issues/1124)) ([b5d409e](https://github.com/yschimke/compose-preview-server/commit/b5d409e60bdaf6a1cfd077844f0acd7783ceed80))
* **mcp:** add portable MCP App preview viewer ([#1156](https://github.com/yschimke/compose-preview-server/issues/1156)) ([57f69e9](https://github.com/yschimke/compose-preview-server/commit/57f69e972c92d23e32a6b34cdc556829fe7dd4f1))
* **mcp:** report design comment counts, native-render availability and workspace status ([#1144](https://github.com/yschimke/compose-preview-server/issues/1144)) ([1ea3fcd](https://github.com/yschimke/compose-preview-server/commit/1ea3fcd3725a1869a144ab19ebf137c173321280))
* **mcp:** report unavailable native rendering ([#1143](https://github.com/yschimke/compose-preview-server/issues/1143)) ([75422f1](https://github.com/yschimke/compose-preview-server/commit/75422f1bb4da0ead7a666f8126b38a1647524a07))


### Bug Fixes

* **serve:** confirm before a grant link replaces a browser's grant ([#1155](https://github.com/yschimke/compose-preview-server/issues/1155)) ([fc7d79f](https://github.com/yschimke/compose-preview-server/commit/fc7d79fcb854221040a876de72272b05b0e3c040))
* **serve:** keep grant browser sessions authenticated ([#1134](https://github.com/yschimke/compose-preview-server/issues/1134)) ([bc36b12](https://github.com/yschimke/compose-preview-server/commit/bc36b120eb116586b1c3b872d61e21a9123fe290))
* **ui-builder:** keep create redirect reachable ([#1141](https://github.com/yschimke/compose-preview-server/issues/1141)) ([1d97cfe](https://github.com/yschimke/compose-preview-server/commit/1d97cfe2439dbef13f9bdddb134ffb84c09debe1))

## [3.74.0](https://github.com/yschimke/compose-preview-server/compare/v3.73.0...v3.74.0) (2026-09-26)


### Features

* **config:** repoint Glimmer catalogs ([#1125](https://github.com/yschimke/compose-preview-server/issues/1125)) ([dd0d76c](https://github.com/yschimke/compose-preview-server/commit/dd0d76c9416d26004e99ea118eb070c554271349))


### Bug Fixes

* **serve:** reserve the /a2ui route segment for site hosts ([#1131](https://github.com/yschimke/compose-preview-server/issues/1131)) ([5bd122f](https://github.com/yschimke/compose-preview-server/commit/5bd122f16dec9b3ca98d7c40da73c742c12cf5f3))

## [3.73.0](https://github.com/yschimke/compose-preview-server/compare/v3.72.0...v3.73.0) (2026-09-26)


### Features

* **deploy:** default the UI builder to m3-catalog alone ([#1115](https://github.com/yschimke/compose-preview-server/issues/1115)) ([5d5f2fb](https://github.com/yschimke/compose-preview-server/commit/5d5f2fb8b35fd8846bc30a24864060c8c4e0dff9))
* **serve:** follow a delegating preview's imported call into its own file ([#1121](https://github.com/yschimke/compose-preview-server/issues/1121)) ([efff579](https://github.com/yschimke/compose-preview-server/commit/efff579467a6b9e1e4a1ed02e3f68acf83bb00b0))
* **serve:** open any A2UI document preview in the playground, and link to it ([#1122](https://github.com/yschimke/compose-preview-server/issues/1122)) ([54e8d33](https://github.com/yschimke/compose-preview-server/commit/54e8d33ddc65f63751c5d3b74e56690a3eac8cea))


### Bug Fixes

* **serve:** report what the followed-call closure leaves out as residue ([#1123](https://github.com/yschimke/compose-preview-server/issues/1123)) ([66da42d](https://github.com/yschimke/compose-preview-server/commit/66da42dabde842a48696ac94c83c1df0fc16e825))
* **serve:** serve a published catalog's A2UI playground from its live bundle ([#1118](https://github.com/yschimke/compose-preview-server/issues/1118)) ([99253f0](https://github.com/yschimke/compose-preview-server/commit/99253f08b744c025ace329ea72469cf896d25dab))

## [3.72.0](https://github.com/yschimke/compose-preview-server/compare/v3.71.0...v3.72.0) (2026-09-26)


### Features

* A2UI playground — POST render, /{system}/a2ui page and a2ui render CLI ([#1095](https://github.com/yschimke/compose-preview-server/issues/1095)) ([7d93842](https://github.com/yschimke/compose-preview-server/commit/7d9384212047a22b6a3bb284a3e40c907d92951c))
* **auth:** tidy GitHub sign-in token lifecycle and return paths ([#1091](https://github.com/yschimke/compose-preview-server/issues/1091)) ([497178a](https://github.com/yschimke/compose-preview-server/commit/497178a8967799e96484010248c7c0a81fd758bd))
* **deploy:** serve the A2UI catalog and its AndroidX samples on preview.coo.ee ([#1089](https://github.com/yschimke/compose-preview-server/issues/1089)) ([2240d54](https://github.com/yschimke/compose-preview-server/commit/2240d54bca44dd7121f7bd8b07bbede7f926a0a0))
* **serve:** let an access request name the design it is for ([#1112](https://github.com/yschimke/compose-preview-server/issues/1112)) ([4d67f0d](https://github.com/yschimke/compose-preview-server/commit/4d67f0d4370f9a69295ae51790127d58b66f5002))
* **server:** set a Content-Security-Policy on rendered pages ([#1111](https://github.com/yschimke/compose-preview-server/issues/1111)) ([3862e76](https://github.com/yschimke/compose-preview-server/commit/3862e76d055913769928bd12098bc653ff20588d))
* **ui-builder:** serve the A2UI catalog's JSON and Compose exports on compose-ui-builder 3.62.0 ([#1110](https://github.com/yschimke/compose-preview-server/issues/1110)) ([a508468](https://github.com/yschimke/compose-preview-server/commit/a508468c839263a1a0dc0a2745d6c3e1da0aaa63))
* **ui-builder:** tidy public-reader payloads and store file modes ([#1104](https://github.com/yschimke/compose-preview-server/issues/1104)) ([ac9f0cb](https://github.com/yschimke/compose-preview-server/commit/ac9f0cbe43c85c0faa592565ef46b77b10f251f5))


### Bug Fixes

* **auth:** never ask GitHub sign-in for repository access ([#1088](https://github.com/yschimke/compose-preview-server/issues/1088)) ([9a41e4c](https://github.com/yschimke/compose-preview-server/commit/9a41e4ce1cfd494c1efb379c401bdf7fd9c16d22))
* **deps:** move to compose-ui-builder 3.63.0, compose-ai-tools 2.26.1 and daemon 3.9.0 ([#1113](https://github.com/yschimke/compose-preview-server/issues/1113)) ([7660562](https://github.com/yschimke/compose-preview-server/commit/7660562d1209e661458dc59fb227789561da6caa))
* **report:** only attach screenshots from public pages by default ([#1103](https://github.com/yschimke/compose-preview-server/issues/1103)) ([c71516a](https://github.com/yschimke/compose-preview-server/commit/c71516a39739245d62a128e5321d1a9b21305036))
* **serve:** check image-upload tokens against this app ([#1101](https://github.com/yschimke/compose-preview-server/issues/1101)) ([427a8eb](https://github.com/yschimke/compose-preview-server/commit/427a8eb05f7195ecd2c449f40423a84545ccfbe4))
* **serve:** keep the browse token in a cookie instead of page URLs ([#1107](https://github.com/yschimke/compose-preview-server/issues/1107)) ([ba1f354](https://github.com/yschimke/compose-preview-server/commit/ba1f35401e8bcf2cadbf3d67acb2b96439e26894))
* **serve:** require same-origin requests for browser-session writes ([#1100](https://github.com/yschimke/compose-preview-server/issues/1100)) ([db162d5](https://github.com/yschimke/compose-preview-server/commit/db162d54eb49a8ba9d6320daf6a212fc727f5609))
* **serve:** tidy admin token handling and forwarded-header use ([#1099](https://github.com/yschimke/compose-preview-server/issues/1099)) ([e91cbb6](https://github.com/yschimke/compose-preview-server/commit/e91cbb65a13fc5deca88ff78f92ff8bfb60490cb))
* **serve:** tidy agent-grant approval and status pages ([#1097](https://github.com/yschimke/compose-preview-server/issues/1097)) ([f74aaa7](https://github.com/yschimke/compose-preview-server/commit/f74aaa774954445afcefb9550babfacc211e9475))
* **serve:** tidy session cookie handling ([#1098](https://github.com/yschimke/compose-preview-server/issues/1098)) ([fe25194](https://github.com/yschimke/compose-preview-server/commit/fe25194c83d2fda1d68b54c8408cf467640747c0))
* **ui-builder:** match administrators by the actor's own id ([#1094](https://github.com/yschimke/compose-preview-server/issues/1094)) ([cf540c0](https://github.com/yschimke/compose-preview-server/commit/cf540c02fc9b559acf58d8349cf66d967e57f1d1))
* **ui-builder:** shape the MCP comment notice for public readers ([#1106](https://github.com/yschimke/compose-preview-server/issues/1106)) ([b11e2bf](https://github.com/yschimke/compose-preview-server/commit/b11e2bff6b06b344da32f246c7e9ac84b9c6583e))
* **ui-builder:** tidy comment thread permissions and webhook payloads ([#1102](https://github.com/yschimke/compose-preview-server/issues/1102)) ([31741a4](https://github.com/yschimke/compose-preview-server/commit/31741a495d4d9cb692f98d1e6c9bcd3a6b0c7f6e))

## [3.71.0](https://github.com/yschimke/compose-preview-server/compare/v3.70.0...v3.71.0) (2026-09-26)


### Bug Fixes

* **ui-builder:** move compose-ui-builder to 3.60.0, so Wear device previews draw the widget and the selection card can be closed ([#1086](https://github.com/yschimke/compose-preview-server/issues/1086)) ([0e36394](https://github.com/yschimke/compose-preview-server/commit/0e36394fe1f9d7c3a1dcd24d7093dcb01305901b))

## [3.70.0](https://github.com/yschimke/compose-preview-server/compare/v3.69.0...v3.70.0) (2026-09-26)


### Bug Fixes

* **ui-builder:** move compose-ui-builder to 3.59.0, so a reloaded editor starts ([#1083](https://github.com/yschimke/compose-preview-server/issues/1083)) ([3796ffa](https://github.com/yschimke/compose-preview-server/commit/3796ffae3c20f8bb189c3cc2a985bee9a8d93921))

## [3.69.0](https://github.com/yschimke/compose-preview-server/compare/v3.68.0...v3.69.0) (2026-09-25)


### Bug Fixes

* **ui-builder:** move compose-ui-builder to 3.58.0, so a phone draws the canvas full size and an edit does not blank it ([#1082](https://github.com/yschimke/compose-preview-server/issues/1082)) ([46718a5](https://github.com/yschimke/compose-preview-server/commit/46718a52a2df2654d2664cdeda5c8a1e8cf6f5e4))

## [3.68.0](https://github.com/yschimke/compose-preview-server/compare/v3.67.0...v3.68.0) (2026-09-25)


### Bug Fixes

* **ui-builder:** move compose-ui-builder to 3.56.0 for the visual property editors ([#1080](https://github.com/yschimke/compose-preview-server/issues/1080)) ([805214a](https://github.com/yschimke/compose-preview-server/commit/805214ad9cf8ec6e5ee9ad831251177d04316e8a))

## [3.67.0](https://github.com/yschimke/compose-preview-server/compare/v3.66.0...v3.67.0) (2026-09-25)


### Features

* org sign-in, public designs, design history, unfurls, installable app, and redirect-after-POST ([#1073](https://github.com/yschimke/compose-preview-server/issues/1073)) ([ea376ea](https://github.com/yschimke/compose-preview-server/commit/ea376ea2a1222acea1c57189411e48bf61213ecf))


### Bug Fixes

* **ui-builder:** move compose-ui-builder to 3.55.0, so the editor's boot screen is gone at ready ([#1078](https://github.com/yschimke/compose-preview-server/issues/1078)) ([80aeafc](https://github.com/yschimke/compose-preview-server/commit/80aeafc083be2a1e8aa386700915e08637c5674c))
* **ui-builder:** pad an exported Scaffold's content by the padding it is handed ([#1075](https://github.com/yschimke/compose-preview-server/issues/1075)) ([c544330](https://github.com/yschimke/compose-preview-server/commit/c5443303fdd13b560665a061f735e50f11e197f8))
* unbreak main — compose-ui-builder 3.54.0, reserved app-install routes, public-default create response ([#1077](https://github.com/yschimke/compose-preview-server/issues/1077)) ([23b89ea](https://github.com/yschimke/compose-preview-server/commit/23b89ea060f7aef52ad67f4de04d36d32e38859d))


### Performance Improvements

* **ui-builder:** serve the editor bundle gzipped and streamed, and authorize its shell cheaply ([#1072](https://github.com/yschimke/compose-preview-server/issues/1072)) ([bc89196](https://github.com/yschimke/compose-preview-server/commit/bc891964a0b8e2b0da3d3c853ed77212344bc0a1))

## [3.66.0](https://github.com/yschimke/compose-preview-server/compare/v3.65.0...v3.66.0) (2026-09-25)


### Bug Fixes

* **daemon:** move compose-preview-daemon to 3.8.4, so a Skiko mismatch is diagnosed as classpath skew ([#1074](https://github.com/yschimke/compose-preview-server/issues/1074)) ([2b984e1](https://github.com/yschimke/compose-preview-server/commit/2b984e1cd5cb1ffa1b3b752333408d6cde9a6314))
* **playground:** replace a stale host Skiko native instead of appending beside it ([#1070](https://github.com/yschimke/compose-preview-server/issues/1070)) ([44ce29b](https://github.com/yschimke/compose-preview-server/commit/44ce29b8a57d4eda6c144dc115f829c39ef09a8d))
* **playground:** surface a native render's failure instead of timing out on it ([#1069](https://github.com/yschimke/compose-preview-server/issues/1069)) ([5de480a](https://github.com/yschimke/compose-preview-server/commit/5de480a60a53cab4cecd050362f62c3c9bea8d8a))

## [3.65.0](https://github.com/yschimke/compose-preview-server/compare/v3.64.0...v3.65.0) (2026-09-25)


### Bug Fixes

* **ci:** bound each design render, and move compose-ui-builder to 3.53.0 ([#1066](https://github.com/yschimke/compose-preview-server/issues/1066)) ([4d9b967](https://github.com/yschimke/compose-preview-server/commit/4d9b96761c0d475062cbdebf53da7c17d5cf37db))
* **playground:** pair a catalog's Skiko bindings with their own host native ([#1065](https://github.com/yschimke/compose-preview-server/issues/1065)) ([ef36004](https://github.com/yschimke/compose-preview-server/commit/ef3600419cc6c7bd82e15119f958963c9a1118c7))

## [3.64.0](https://github.com/yschimke/compose-preview-server/compare/v3.63.0...v3.64.0) (2026-09-25)


### Bug Fixes

* **ui-builder:** a republished catalog moves the designs it stranded, when the move would succeed ([#1062](https://github.com/yschimke/compose-preview-server/issues/1062)) ([5227b9a](https://github.com/yschimke/compose-preview-server/commit/5227b9aec80560598d9cdb2c9cac6939131e2e54))
* **ui-builder:** move compose-ui-builder to 3.52.0, so google-home-wear renders ([#1063](https://github.com/yschimke/compose-preview-server/issues/1063)) ([9b5ae9d](https://github.com/yschimke/compose-preview-server/commit/9b5ae9d5ce39ecc6dd4f8dc7d58f00ea0a680e12))

## [3.63.0](https://github.com/yschimke/compose-preview-server/compare/v3.62.0...v3.63.0) (2026-09-25)


### Bug Fixes

* **ui-builder:** move compose-ui-builder to 3.51.0, so a widget's background picture exports in the editor ([#1060](https://github.com/yschimke/compose-preview-server/issues/1060)) ([bb62ffa](https://github.com/yschimke/compose-preview-server/commit/bb62ffa5c0e966fa2a4ef2d5b75a4c7b3f2ddf84))

## [3.62.0](https://github.com/yschimke/compose-preview-server/compare/v3.61.0...v3.62.0) (2026-09-25)


### Bug Fixes

* **ui-builder:** a republished builder catalog reaches a running server ([#1058](https://github.com/yschimke/compose-preview-server/issues/1058)) ([a9fd544](https://github.com/yschimke/compose-preview-server/commit/a9fd544643ccf462b6c417c4b09f4e7e09f8e8d9))

## [3.61.0](https://github.com/yschimke/compose-preview-server/compare/v3.60.0...v3.61.0) (2026-09-25)


### Features

* **ci:** let the design-render lane run once per catalog ([#1055](https://github.com/yschimke/compose-preview-server/issues/1055)) ([9001abe](https://github.com/yschimke/compose-preview-server/commit/9001abed94790556a96c36be6707e3420fe73b16))

## [3.60.0](https://github.com/yschimke/compose-preview-server/compare/v3.59.0...v3.60.0) (2026-09-25)


### Features

* **ui-builder:** cache the design list's card pictures and draw them ahead of the reader ([#1052](https://github.com/yschimke/compose-preview-server/issues/1052)) ([af7720b](https://github.com/yschimke/compose-preview-server/commit/af7720b7935b7a7af55d6a93064c02aae638dfbd))

## [3.59.0](https://github.com/yschimke/compose-preview-server/compare/v3.58.0...v3.59.0) (2026-09-24)


### Bug Fixes

* **deps:** update androidx-compose to v1.0.0-alpha20 ([#1042](https://github.com/yschimke/compose-preview-server/issues/1042)) ([e8d9430](https://github.com/yschimke/compose-preview-server/commit/e8d9430342fee2f6bb4744f60d482311bdb334d3))
* **deps:** update dependency ee.schimke.composeai:rc-player-compose to v1.70.0 ([#1045](https://github.com/yschimke/compose-preview-server/issues/1045)) ([bf878a3](https://github.com/yschimke/compose-preview-server/commit/bf878a33a47ec9377a26cb2bd955fe434b175f29))
* **deps:** update dependency ee.schimke.composeai:rc-players-bom to v1.70.0 ([#1046](https://github.com/yschimke/compose-preview-server/issues/1046)) ([12102ef](https://github.com/yschimke/compose-preview-server/commit/12102efcbef48c6da4865eff80ebbfaf6bfd3321))
* **deps:** update dependency io.github.classgraph:classgraph to v4.8.196 ([#1043](https://github.com/yschimke/compose-preview-server/issues/1043)) ([16e2b96](https://github.com/yschimke/compose-preview-server/commit/16e2b96ed3e87406da0b46086905f232aee38a63))
* **deps:** update design-parity packages to v1.1.0 ([#1047](https://github.com/yschimke/compose-preview-server/issues/1047)) ([da8721c](https://github.com/yschimke/compose-preview-server/commit/da8721cd650ff08fa766c160bfc98fbea0a83aaf))

## [3.58.0](https://github.com/yschimke/compose-preview-server/compare/v3.57.0...v3.58.0) (2026-09-24)


### Features

* **ui-builder:** pin the editor per instance in catalogs.json ([#1036](https://github.com/yschimke/compose-preview-server/issues/1036)) ([2b05545](https://github.com/yschimke/compose-preview-server/commit/2b05545b5af283b7d9a1c5b45a14b345bbb38427))


### Bug Fixes

* **deploy:** carry window-core onto the image's renderer sidecar ([#1038](https://github.com/yschimke/compose-preview-server/issues/1038)) ([c3b6096](https://github.com/yschimke/compose-preview-server/commit/c3b6096cd376ed0c774ca2e986677ba6b26da28e))

## [3.57.0](https://github.com/yschimke/compose-preview-server/compare/v3.56.0...v3.57.0) (2026-09-24)


### Features

* **ui-builder:** group the designs page by folder ([#1031](https://github.com/yschimke/compose-preview-server/issues/1031)) ([e526a40](https://github.com/yschimke/compose-preview-server/commit/e526a40bdf243786db8519bfe3dafe5149fb4359))

## [3.56.0](https://github.com/yschimke/compose-preview-server/compare/v3.55.0...v3.56.0) (2026-09-24)


### Features

* **ui-builder:** let a signed-in reader request temporary edit access ([#1025](https://github.com/yschimke/compose-preview-server/issues/1025)) ([ab44080](https://github.com/yschimke/compose-preview-server/commit/ab44080714160536a531d55c05d25fd2e6b5bb77))

## [3.55.0](https://github.com/yschimke/compose-preview-server/compare/v3.54.0...v3.55.0) (2026-09-24)


### ⚠ BREAKING CHANGES

* **ui-builder:** follow the export projection to its own package ([#1022](https://github.com/yschimke/compose-preview-server/issues/1022))

### Features

* **ui-builder:** read-only access for any signed-in GitHub account ([#1024](https://github.com/yschimke/compose-preview-server/issues/1024)) ([6466626](https://github.com/yschimke/compose-preview-server/commit/6466626674b78f48340d12bc7d3bf64805e13ec3))


### Code Refactoring

* **ui-builder:** follow the export projection to its own package ([#1022](https://github.com/yschimke/compose-preview-server/issues/1022)) ([1b41990](https://github.com/yschimke/compose-preview-server/commit/1b41990aec130a532d14085a97ee76c45cfac603))

## [3.54.0](https://github.com/yschimke/compose-preview-server/compare/v3.53.0...v3.54.0) (2026-09-23)


### Bug Fixes

* **ui-builder:** update editor to 3.42.0 ([#1019](https://github.com/yschimke/compose-preview-server/issues/1019)) ([5e43d9e](https://github.com/yschimke/compose-preview-server/commit/5e43d9e124bedc013371802f85c03a84cf9beebb))

## [3.53.0](https://github.com/yschimke/compose-preview-server/compare/v3.52.0...v3.53.0) (2026-09-23)


### Bug Fixes

* **deploy:** apply UI builder admin image default ([#1017](https://github.com/yschimke/compose-preview-server/issues/1017)) ([ac0c36c](https://github.com/yschimke/compose-preview-server/commit/ac0c36cde15349b80a64a9c8f031f1c9cda10542))

## [3.52.0](https://github.com/yschimke/compose-preview-server/compare/v3.51.0...v3.52.0) (2026-09-23)


### Features

* **ui-builder:** configure administrator actors ([#1015](https://github.com/yschimke/compose-preview-server/issues/1015)) ([6aa7b0c](https://github.com/yschimke/compose-preview-server/commit/6aa7b0c21f8971b9d01bb080949953cf39e564ab))


### Bug Fixes

* **ui-builder:** authorize sidecars for unavailable designs ([#1014](https://github.com/yschimke/compose-preview-server/issues/1014)) ([5d6cf7f](https://github.com/yschimke/compose-preview-server/commit/5d6cf7f200da0b26f50f7c146bfe7795cc18ae4a))

## [3.51.0](https://github.com/yschimke/compose-preview-server/compare/v3.50.0...v3.51.0) (2026-09-23)


### Features

* **ui-builder:** persist shared design folders ([#1013](https://github.com/yschimke/compose-preview-server/issues/1013)) ([ce8d2f1](https://github.com/yschimke/compose-preview-server/commit/ce8d2f12999b8483b1b204a0d3ae5c65669e3539))


### Bug Fixes

* **deps:** update compose-ai-tools ([#1010](https://github.com/yschimke/compose-preview-server/issues/1010)) ([57d64a7](https://github.com/yschimke/compose-preview-server/commit/57d64a7e09e338dbc6161ceee6db250a16bb245b))
* **deps:** update compose-multiplatform to v1.12.1 ([#1008](https://github.com/yschimke/compose-preview-server/issues/1008)) ([c3a252d](https://github.com/yschimke/compose-preview-server/commit/c3a252d35838665090a3e7113e4ba755b1bf6523))
* detach sites before catalog repository moves ([#1012](https://github.com/yschimke/compose-preview-server/issues/1012)) ([b951ba4](https://github.com/yschimke/compose-preview-server/commit/b951ba4208ebb038b00134b6984e4efeeb350bfd))

## [3.50.0](https://github.com/yschimke/compose-preview-server/compare/v3.49.0...v3.50.0) (2026-09-22)


### Bug Fixes

* accept Remote Compose runtime metadata ([#1001](https://github.com/yschimke/compose-preview-server/issues/1001)) ([b3f3d11](https://github.com/yschimke/compose-preview-server/commit/b3f3d117ec2e19f4a0619191c00f2ac09c31a7aa))

## [3.49.0](https://github.com/yschimke/compose-preview-server/compare/v3.48.0...v3.49.0) (2026-09-22)


### Features

* route source export through catalog adapters ([#998](https://github.com/yschimke/compose-preview-server/issues/998)) ([4ac4883](https://github.com/yschimke/compose-preview-server/commit/4ac488387eb2c3887df061c14a5550f83dc62c04))


### Bug Fixes

* pin server to source export adapter SDK ([#1000](https://github.com/yschimke/compose-preview-server/issues/1000)) ([c80edc2](https://github.com/yschimke/compose-preview-server/commit/c80edc23f5e79a051e1dd74cf312663f0177171c))

## [3.48.0](https://github.com/yschimke/compose-preview-server/compare/v3.47.0...v3.48.0) (2026-09-22)


### Bug Fixes

* load Wear builder policy by logical id ([#995](https://github.com/yschimke/compose-preview-server/issues/995)) ([f23b9fa](https://github.com/yschimke/compose-preview-server/commit/f23b9fadc28c3c584ec3f28aee641ba2d52d1809))

## [3.47.0](https://github.com/yschimke/compose-preview-server/compare/v3.46.0...v3.47.0) (2026-09-22)


### Features

* **serve-web:** compare parallel preview semantics ([#991](https://github.com/yschimke/compose-preview-server/issues/991)) ([2e742d4](https://github.com/yschimke/compose-preview-server/commit/2e742d4ef7d1466507b4ba44bdfedfc3cb284337))


### Bug Fixes

* serve published Wear builder catalog ([#994](https://github.com/yschimke/compose-preview-server/issues/994)) ([7c1c2e2](https://github.com/yschimke/compose-preview-server/commit/7c1c2e298a3d3d2e1d241833c17f01816028e7ff))

## [3.46.0](https://github.com/yschimke/compose-preview-server/compare/v3.45.0...v3.46.0) (2026-09-22)


### Bug Fixes

* retain legacy UI builder canvas ([#992](https://github.com/yschimke/compose-preview-server/issues/992)) ([b61d83b](https://github.com/yschimke/compose-preview-server/commit/b61d83b575019eb7718387b5879144a5150ae4e0))
* return delivered catalog runtime pins ([#988](https://github.com/yschimke/compose-preview-server/issues/988)) ([cd82b8b](https://github.com/yschimke/compose-preview-server/commit/cd82b8bdf56e584318f8eaf56ca08edf7891f6dc))
* **serve:** tune catalog RSS changes ([#989](https://github.com/yschimke/compose-preview-server/issues/989)) ([a41981b](https://github.com/yschimke/compose-preview-server/commit/a41981b1b3bb4edb0bcf8223cdf36411d9c8a836))

## [3.45.0](https://github.com/yschimke/compose-preview-server/compare/v3.44.0...v3.45.0) (2026-09-21)


### Bug Fixes

* **deploy:** enable Wear authoring on hosted builder ([#985](https://github.com/yschimke/compose-preview-server/issues/985)) ([96c9e61](https://github.com/yschimke/compose-preview-server/commit/96c9e610572f8d6797c78b326098548c5c466f74))

## [3.44.0](https://github.com/yschimke/compose-preview-server/compare/v3.43.0...v3.44.0) (2026-09-21)


### Bug Fixes

* recover historical catalog runtimes ([#982](https://github.com/yschimke/compose-preview-server/issues/982)) ([e82178f](https://github.com/yschimke/compose-preview-server/commit/e82178f117f225f7ef522ebeb36ed644650ec2ea))

## [3.43.0](https://github.com/yschimke/compose-preview-server/compare/v3.42.0...v3.43.0) (2026-09-21)


### Features

* **ui-builder:** recover historical catalog runtimes ([#972](https://github.com/yschimke/compose-preview-server/issues/972)) ([e6012a9](https://github.com/yschimke/compose-preview-server/commit/e6012a9fc211375255e6dfddb45ac6e4a688fe71))


### Bug Fixes

* **deps:** update compose-ai-tools ([#977](https://github.com/yschimke/compose-preview-server/issues/977)) ([28aff63](https://github.com/yschimke/compose-preview-server/commit/28aff6396ec5f17782aadb61633ff96dc6c0496f))
* **deps:** update dependency ee.schimke.composeai:compose-preview-contracts-bom to v3.6.0 ([#979](https://github.com/yschimke/compose-preview-server/issues/979)) ([89d8d2a](https://github.com/yschimke/compose-preview-server/commit/89d8d2a6b347ba5361ba57460e97570e104ed80d))
* **deps:** update dependency ee.schimke.composeai:rc-player-compose to v1.69.0 ([#980](https://github.com/yschimke/compose-preview-server/issues/980)) ([7d05a52](https://github.com/yschimke/compose-preview-server/commit/7d05a52b72e3fd54aec66f7dbcd9cbea8ef0b541))
* **ui-builder:** expose catalog pin recovery ([#971](https://github.com/yschimke/compose-preview-server/issues/971)) ([9ff9e3c](https://github.com/yschimke/compose-preview-server/commit/9ff9e3c2abced5345361d205cc315827b5f7edfc))

## [3.42.0](https://github.com/yschimke/compose-preview-server/compare/v3.41.0...v3.42.0) (2026-09-20)


### Features

* **ui-builder:** stage catalog renderer runtimes ([#964](https://github.com/yschimke/compose-preview-server/issues/964)) ([893d7f7](https://github.com/yschimke/compose-preview-server/commit/893d7f7843c74a935f9dfd6c9af47f0d0892f6bf))


### Bug Fixes

* **deps:** update compose ui builder to 3.32.0 ([#969](https://github.com/yschimke/compose-preview-server/issues/969)) ([6adc83b](https://github.com/yschimke/compose-preview-server/commit/6adc83bc808bb9b9304e2d851d20b4cf7a99aa78))
* **ui-builder:** preserve runtime identity on refresh ([#968](https://github.com/yschimke/compose-preview-server/issues/968)) ([c20ea90](https://github.com/yschimke/compose-preview-server/commit/c20ea906f8606d6fdfafe098d4186f393d581f2c))
* **ui-builder:** record canvas mapping decoder shape ([#965](https://github.com/yschimke/compose-preview-server/issues/965)) ([2675944](https://github.com/yschimke/compose-preview-server/commit/267594418290c47baf9345c862259cfe45e5785c))
* **ui-builder:** validate canvas mapping objects ([#967](https://github.com/yschimke/compose-preview-server/issues/967)) ([5698534](https://github.com/yschimke/compose-preview-server/commit/56985348b4d9e341df5fd98603e06a43b5050437))

## [3.41.0](https://github.com/yschimke/compose-preview-server/compare/v3.40.0...v3.41.0) (2026-09-20)


### Features

* **ui-builder:** compose a catalog's unrolled mock onto the canvas lane ([#958](https://github.com/yschimke/compose-preview-server/issues/958)) ([78d0ed3](https://github.com/yschimke/compose-preview-server/commit/78d0ed3bce4030897f707c3bfad3dd5fb14f55aa))
* **ui-builder:** compose catalog render declarations ([#963](https://github.com/yschimke/compose-preview-server/issues/963)) ([25c439a](https://github.com/yschimke/compose-preview-server/commit/25c439aa67ca45e4eb8c857bd0111ad6ec1405cf))


### Bug Fixes

* **release:** let the distribution lane be re-run for an existing tag ([#951](https://github.com/yschimke/compose-preview-server/issues/951)) ([a7e95b8](https://github.com/yschimke/compose-preview-server/commit/a7e95b8ba0f709541f7fb3984fb3346affbe0101))
* **serve:** name the capability ceiling where an agent's ask is narrowed away ([#953](https://github.com/yschimke/compose-preview-server/issues/953)) ([d2735dd](https://github.com/yschimke/compose-preview-server/commit/d2735dd02464805d73216de416ceb750bed2579e))
* **serve:** pass --module to the build host, and select it from discovery ([#956](https://github.com/yschimke/compose-preview-server/issues/956)) ([449f71d](https://github.com/yschimke/compose-preview-server/commit/449f71ddc845410ab702613e870db2dc685e2c53))
* **ui-builder:** publish catalog canvas adapters ([#962](https://github.com/yschimke/compose-preview-server/issues/962)) ([2aefe07](https://github.com/yschimke/compose-preview-server/commit/2aefe07fd4de18df71f4f2850f5f267a0882cacf))

## [3.40.0](https://github.com/yschimke/compose-preview-server/compare/v3.39.0...v3.40.0) (2026-09-17)


### ⚠ BREAKING CHANGES

* extract the UI builder, and consume it as a composite build ([#942](https://github.com/yschimke/compose-preview-server/issues/942))

### Features

* **ci:** the design-render lane, beside the CLI it drives ([#947](https://github.com/yschimke/compose-preview-server/issues/947)) ([3ca6c14](https://github.com/yschimke/compose-preview-server/commit/3ca6c14318faff98e0abee1a40ada2c47749ea87))


### Bug Fixes

* **ci:** the design render step runs under dash, not bash ([#948](https://github.com/yschimke/compose-preview-server/issues/948)) ([56c34a1](https://github.com/yschimke/compose-preview-server/commit/56c34a187d23d0f80d332fb6d6be5b3c7c89c8af))
* **deps:** update compose-ai-tools ([#934](https://github.com/yschimke/compose-preview-server/issues/934)) ([71031f9](https://github.com/yschimke/compose-preview-server/commit/71031f91d793b793ec6a15f131d19e4e04333045))
* **deps:** update compose-preview-daemon ([#935](https://github.com/yschimke/compose-preview-server/issues/935)) ([90ebb9a](https://github.com/yschimke/compose-preview-server/commit/90ebb9ae202da47d2d8b4d3f76240d70bf19ec01))
* **deps:** update dependency ee.schimke.composeai:rc-player-compose to v1.65.0 ([#937](https://github.com/yschimke/compose-preview-server/issues/937)) ([4ed24a8](https://github.com/yschimke/compose-preview-server/commit/4ed24a828c2149f70308bba4b5472f39b2ade61a))
* **deps:** update ktor to v3.6.0 ([#938](https://github.com/yschimke/compose-preview-server/issues/938)) ([fd6dbcd](https://github.com/yschimke/compose-preview-server/commit/fd6dbcd7ecab4e0756140e914e50bd99a62b9ad5))
* **harness:** read the UI-builder checkout under the name CI sets ([#946](https://github.com/yschimke/compose-preview-server/issues/946)) ([82c809e](https://github.com/yschimke/compose-preview-server/commit/82c809e9b6a73791b064c8a5b26704808dbb1ac6))
* **harness:** serve the UI-builder distributions from their own checkout ([#943](https://github.com/yschimke/compose-preview-server/issues/943)) ([0a0a93c](https://github.com/yschimke/compose-preview-server/commit/0a0a93ca596796cf9b25d47bf0f826b077fe9f74))


### Build System

* extract the UI builder, and consume it as a composite build ([#942](https://github.com/yschimke/compose-preview-server/issues/942)) ([c60c117](https://github.com/yschimke/compose-preview-server/commit/c60c11704ec26a3110c56fa93e275783d0e89d05))

## [3.39.0](https://github.com/yschimke/compose-preview-server/compare/v3.38.0...v3.39.0) (2026-09-17)


### Features

* **deploy:** gate readiness and the rollout on the design systems rendering ([#921](https://github.com/yschimke/compose-preview-server/issues/921)) ([e20ef81](https://github.com/yschimke/compose-preview-server/commit/e20ef8169db4bbf28690df8ea4b7cd6d167f36c2))
* **ui-builder:** add `layout/flow-row`, a row that wraps ([#923](https://github.com/yschimke/compose-preview-server/issues/923)) ([68a5584](https://github.com/yschimke/compose-preview-server/commit/68a5584bac7dfdd4463b4e7c36ffcc4686c16e4a))
* **ui-builder:** make /ui-builder/designs a file manager ([#927](https://github.com/yschimke/compose-preview-server/issues/927)) ([171d5e6](https://github.com/yschimke/compose-preview-server/commit/171d5e69c3bf199736329744871902f2237edf98))
* **ui-builder:** write `asset/image` on a Wear screen ([#922](https://github.com/yschimke/compose-preview-server/issues/922)) ([83c6cd5](https://github.com/yschimke/compose-preview-server/commit/83c6cd580dbfe50f2147f150b7632b36eab5c7a1))


### Bug Fixes

* **harness:** converge the Jetcaster oracle on the design's pane widths ([#928](https://github.com/yschimke/compose-preview-server/issues/928)) ([994e74e](https://github.com/yschimke/compose-preview-server/commit/994e74e36fe5db78f3bc3fa72718e3924a81e1b0))
* **ui-builder:** export and render the designs this repository ships ([#930](https://github.com/yschimke/compose-preview-server/issues/930)) ([6f03c7a](https://github.com/yschimke/compose-preview-server/commit/6f03c7affd3f3e1fadfb71514b068651803866e3))
* **ui-builder:** read the pane scaffold's authored widths ([#924](https://github.com/yschimke/compose-preview-server/issues/924)) ([ebe0b78](https://github.com/yschimke/compose-preview-server/commit/ebe0b78302725b19370bd73a93af2c9c1d9b703b))
* **ui-builder:** stop writing `transformation` on Wear components without one ([#925](https://github.com/yschimke/compose-preview-server/issues/925)) ([fd4c804](https://github.com/yschimke/compose-preview-server/commit/fd4c804249adbaab2108c7df614328724ef0d08f))
* **ui-builder:** withdraw the Remote Compose seams from Wear's borrow set ([#918](https://github.com/yschimke/compose-preview-server/issues/918)) ([4a2d733](https://github.com/yschimke/compose-preview-server/commit/4a2d733481889461cdf5eb2d15566ec315dc1314))

## [3.38.0](https://github.com/yschimke/compose-preview-server/compare/v3.37.0...v3.38.0) (2026-09-17)


### Features

* **deps:** take contracts 3.0.0 and move to its builders ([#910](https://github.com/yschimke/compose-preview-server/issues/910)) ([31c0d3e](https://github.com/yschimke/compose-preview-server/commit/31c0d3e423379683be291cb3b127c6c468947056))
* **deps:** take every upstream line by its BOM, and move to the daemon's builders ([#915](https://github.com/yschimke/compose-preview-server/issues/915)) ([18c45ec](https://github.com/yschimke/compose-preview-server/commit/18c45ecdf34fad6cc26bd8b690851ce1bbe8ab57))
* **design-pages:** composite shared plates beneath the sheet ([#894](https://github.com/yschimke/compose-preview-server/issues/894)) ([e89a15a](https://github.com/yschimke/compose-preview-server/commit/e89a15a2f8805f21293815f79b68062ee7d6ad9a))
* shed resident daemons under memory pressure instead of dying ([#898](https://github.com/yschimke/compose-preview-server/issues/898)) ([053df46](https://github.com/yschimke/compose-preview-server/commit/053df467285a151efcd0ac5c635abc234066e26e))
* **ui-builder:** a Wear sample, and the two things building it found ([#908](https://github.com/yschimke/compose-preview-server/issues/908)) ([5847d2b](https://github.com/yschimke/compose-preview-server/commit/5847d2b7deda7f499c1c7f1c3a40f454af0532e8))
* **ui-builder:** draw Wear components with Wear Compose on the canvas ([#912](https://github.com/yschimke/compose-preview-server/issues/912)) ([50a8e71](https://github.com/yschimke/compose-preview-server/commit/50a8e710d8a8dc7aa0c0a63a3288d014a72c7e64))
* **ui-builder:** five Google app sample designs, at three window sizes ([#902](https://github.com/yschimke/compose-preview-server/issues/902)) ([8987d6b](https://github.com/yschimke/compose-preview-server/commit/8987d6bbe1115e96cce2d9307d104c998fffc2be))
* **ui-builder:** key the canvas dispatch on the catalog's adapter id ([#916](https://github.com/yschimke/compose-preview-server/issues/916)) ([12374f0](https://github.com/yschimke/compose-preview-server/commit/12374f0d9a0dc85e563d578e30037539cc3dc6c5))
* **ui-builder:** make the Screen dock's device section explain itself ([#905](https://github.com/yschimke/compose-preview-server/issues/905)) ([c7cea9e](https://github.com/yschimke/compose-preview-server/commit/c7cea9eee44e90497e623094fc6a0c57336ec13b))


### Bug Fixes

* charge daemon residency on the leased render path too ([#897](https://github.com/yschimke/compose-preview-server/issues/897)) ([b1a391c](https://github.com/yschimke/compose-preview-server/commit/b1a391ca1d45f7d76a11feac32b6a5b4199803d7))
* **deploy:** block meta-externalagent, which was 94% of preview.coo.ee traffic ([#899](https://github.com/yschimke/compose-preview-server/issues/899)) ([09a0ff9](https://github.com/yschimke/compose-preview-server/commit/09a0ff9c851fc2672a663738a6ce12a0c49c1734))
* leave focus indication in the live pane to the rendered UI ([#896](https://github.com/yschimke/compose-preview-server/issues/896)) ([e5c6ad6](https://github.com/yschimke/compose-preview-server/commit/e5c6ad6ccd09554a11c65d78bfed4562704a3acb))
* **ui-builder-export:** format PropertyValueKinds, which is red on main ([#909](https://github.com/yschimke/compose-preview-server/issues/909)) ([6748610](https://github.com/yschimke/compose-preview-server/commit/6748610277bacaad71bfbc628c8a8561536fc88e))
* **ui-builder:** Apply screen settings no longer clears the export devices ([#904](https://github.com/yschimke/compose-preview-server/issues/904)) ([0f7b0ef](https://github.com/yschimke/compose-preview-server/commit/0f7b0ef0a4e46e120b697ede5c863c2174cd9591))
* **ui-builder:** refuse an unknown property wrapper locally, not at the server ([#906](https://github.com/yschimke/compose-preview-server/issues/906)) ([c72290e](https://github.com/yschimke/compose-preview-server/commit/c72290efd3839e4deddfd4d6c912da3191cfff75))

## [3.37.0](https://github.com/yschimke/compose-preview-server/compare/v3.36.0...v3.37.0) (2026-09-16)


### Bug Fixes

* **deps:** take the daemon line to 3.6.1, whose release has its assets ([#892](https://github.com/yschimke/compose-preview-server/issues/892)) ([b383ca2](https://github.com/yschimke/compose-preview-server/commit/b383ca273e5dea85559a90c4804519bee2cab5fe))
* move the tools line to 2.17.0 with the daemon bump ([#890](https://github.com/yschimke/compose-preview-server/issues/890)) ([d32b907](https://github.com/yschimke/compose-preview-server/commit/d32b907576f7f2903f25f20a6d3a8caefd3bdbd4))

## [3.36.0](https://github.com/yschimke/compose-preview-server/compare/v3.35.0...v3.36.0) (2026-09-16)


### Features

* read the shelf role, lanes, call and slot order a builtin now states ([#886](https://github.com/yschimke/compose-preview-server/issues/886)) ([185490a](https://github.com/yschimke/compose-preview-server/commit/185490abf5f4aa90349c367bd3402587b08d4e3a))


### Bug Fixes

* charge catalog daemon residency against the live-seat budget ([#888](https://github.com/yschimke/compose-preview-server/issues/888)) ([b3cd81d](https://github.com/yschimke/compose-preview-server/commit/b3cd81dd884c380510ee3ffe0c265c70b814629b))

## [3.35.0](https://github.com/yschimke/compose-preview-server/compare/v3.34.0...v3.35.0) (2026-09-16)


### Features

* **serve-web:** a loupe on the spec lane, and a report button that stays on the phone ([#877](https://github.com/yschimke/compose-preview-server/issues/877)) ([12a32a3](https://github.com/yschimke/compose-preview-server/commit/12a32a3f11681a2a3a5df121b899d033059894e0))


### Bug Fixes

* **deps:** update compose-ai-tools to v2.15.0 ([#874](https://github.com/yschimke/compose-preview-server/issues/874)) ([7c520b6](https://github.com/yschimke/compose-preview-server/commit/7c520b6d835af70ffc8ed26867e76a8cde5d37ef))
* **deps:** update compose-preview-contracts to v2.20.0 ([#883](https://github.com/yschimke/compose-preview-server/issues/883)) ([9df0041](https://github.com/yschimke/compose-preview-server/commit/9df0041cfefa7b3c8b5cbc1b539b5e239b45a4c2))
* **deps:** update compose-preview-daemon to v3.4.9 ([#878](https://github.com/yschimke/compose-preview-server/issues/878)) ([babb3e0](https://github.com/yschimke/compose-preview-server/commit/babb3e0433125e884425e4aea50b23a7f5e6afcf))
* **deps:** update dependency ee.schimke.composeai:rc-player-compose to v1.63.0 ([#884](https://github.com/yschimke/compose-preview-server/issues/884)) ([76a3bc2](https://github.com/yschimke/compose-preview-server/commit/76a3bc24e153aa81116d61419000332ab55e41b0))

## [3.34.0](https://github.com/yschimke/compose-preview-server/compare/v3.33.0...v3.34.0) (2026-09-15)


### Bug Fixes

* take daemon 3.4.8 ([#872](https://github.com/yschimke/compose-preview-server/issues/872)) ([c10e01e](https://github.com/yschimke/compose-preview-server/commit/c10e01e560b93543a43bed3c6982c51d44919935))

## [3.33.0](https://github.com/yschimke/compose-preview-server/compare/v3.32.0...v3.33.0) (2026-09-15)


### Bug Fixes

* **deploy:** stop forcing Maven Local ([#868](https://github.com/yschimke/compose-preview-server/issues/868)) ([a2df999](https://github.com/yschimke/compose-preview-server/commit/a2df9992d3c392e170aa38f2136aa3c64feec467))
* **deps:** update compose-ai-tools to v2.14.1 ([#871](https://github.com/yschimke/compose-preview-server/issues/871)) ([1b3d222](https://github.com/yschimke/compose-preview-server/commit/1b3d222c26a2bc2a39d97e2c5102d632d33c41b1))
* **deps:** update compose-preview-daemon to v3.4.7 ([#870](https://github.com/yschimke/compose-preview-server/issues/870)) ([84d684f](https://github.com/yschimke/compose-preview-server/commit/84d684fda92042f9186807fff579be2257bc285d))

## [3.32.0](https://github.com/yschimke/compose-preview-server/compare/v3.31.0...v3.32.0) (2026-09-14)


### Features

* add caller-supplied preview backdrops ([#864](https://github.com/yschimke/compose-preview-server/issues/864)) ([4a1cad7](https://github.com/yschimke/compose-preview-server/commit/4a1cad742ae181013eefaae70a968fd4809315f2))
* **ui-builder:** add actor and diagnostic design indexes ([#860](https://github.com/yschimke/compose-preview-server/issues/860)) ([4fd4713](https://github.com/yschimke/compose-preview-server/commit/4fd471306c580dbd457ecdf7989d72d8c7001752))
* **ui-builder:** evolve catalogs and navigate designs ([#866](https://github.com/yschimke/compose-preview-server/issues/866)) ([f5a3317](https://github.com/yschimke/compose-preview-server/commit/f5a3317fa2d9f8e740f6fd9fa8e35748718b895c))


### Bug Fixes

* **deps:** update dependency ee.schimke.composeai:remotecompose-json to v2.13.1 ([#857](https://github.com/yschimke/compose-preview-server/issues/857)) ([1e92a66](https://github.com/yschimke/compose-preview-server/commit/1e92a6610423ea006526233c57ed05c5372feba8))
* **serve:** keep related links when catalogs suspend ([#865](https://github.com/yschimke/compose-preview-server/issues/865)) ([48b02c7](https://github.com/yschimke/compose-preview-server/commit/48b02c745178281162580c9c531200e6de665e0d))
* **ui-builder:** format the foundation test the way ktfmtCheck judges it ([#851](https://github.com/yschimke/compose-preview-server/issues/851)) ([1baff64](https://github.com/yschimke/compose-preview-server/commit/1baff643222b75be1d55e1be05da3c016b3498ae))

## [3.31.0](https://github.com/yschimke/compose-preview-server/compare/v3.30.0...v3.31.0) (2026-09-13)


### Features

* **ui-builder:** give the builder's own vocabulary a component record of its own ([#850](https://github.com/yschimke/compose-preview-server/issues/850)) ([0fa7819](https://github.com/yschimke/compose-preview-server/commit/0fa781966e8689b8b3fe5d5a8f40af0ffb7ebab8))
* **ui-builder:** let a published Remote catalog declare a text size ([#845](https://github.com/yschimke/compose-preview-server/issues/845)) ([2b0f6ca](https://github.com/yschimke/compose-preview-server/commit/2b0f6caa03774327adbde5d237bbde57fd6609bb))
* **ui-builder:** say what moving a design to another catalog would cost ([#844](https://github.com/yschimke/compose-preview-server/issues/844)) ([4d20c0e](https://github.com/yschimke/compose-preview-server/commit/4d20c0e550443a7770f4074b262db1fec38d7ed3))
* **ui-builder:** write the published text component with the m3/text hand ([#848](https://github.com/yschimke/compose-preview-server/issues/848)) ([5a14a38](https://github.com/yschimke/compose-preview-server/commit/5a14a38bc3dbe90531b9d27c1397bbac255d2fdc))


### Bug Fixes

* **ui-builder:** refuse a published catalog paired with another catalog's record ([#849](https://github.com/yschimke/compose-preview-server/issues/849)) ([83a3fa0](https://github.com/yschimke/compose-preview-server/commit/83a3fa015613882860e82996d80a6ca2d4f7d1b5))

## [3.30.0](https://github.com/yschimke/compose-preview-server/compare/v3.29.0...v3.30.0) (2026-09-13)


### Bug Fixes

* **deps:** update compose-preview-daemon to v3.4.5 ([#843](https://github.com/yschimke/compose-preview-server/issues/843)) ([cc9414e](https://github.com/yschimke/compose-preview-server/commit/cc9414e348c1fc5ba892c76108520cdbfaf3f858))
* **ui-builder:** let a catalog take a property away without killing the design ([#840](https://github.com/yschimke/compose-preview-server/issues/840)) ([f126ca1](https://github.com/yschimke/compose-preview-server/commit/f126ca10df1b843f18ed6e1a2235b631d52d741f))

## [3.29.0](https://github.com/yschimke/compose-preview-server/compare/v3.28.0...v3.29.0) (2026-09-13)


### Bug Fixes

* **ui-builder:** draw why a design will not open, instead of a white page ([#836](https://github.com/yschimke/compose-preview-server/issues/836)) ([fac4985](https://github.com/yschimke/compose-preview-server/commit/fac49853a2c81234934256aa82bab9a584948708))

## [3.28.0](https://github.com/yschimke/compose-preview-server/compare/v3.27.0...v3.28.0) (2026-09-13)


### Features

* **ui-builder:** introduce a compose-foundation catalog as the builder-vocabulary donor ([#821](https://github.com/yschimke/compose-preview-server/issues/821)) ([f145ad7](https://github.com/yschimke/compose-preview-server/commit/f145ad768292f7775b4052268c0183d2f13d959f))


### Bug Fixes

* **ci:** make the rollout gate check the process it just deployed ([#817](https://github.com/yschimke/compose-preview-server/issues/817)) ([a14d97a](https://github.com/yschimke/compose-preview-server/commit/a14d97acbea47e49370869064863b4f6df2b97c6))
* **ui-builder:** accept a design pinned to the catalog's other source ([#816](https://github.com/yschimke/compose-preview-server/issues/816)) ([7325af6](https://github.com/yschimke/compose-preview-server/commit/7325af603d74fcf7efe43707d0d0fdfe6e2fb30c))
* **ui-builder:** declare the namespace parts before the union that reads them ([#824](https://github.com/yschimke/compose-preview-server/issues/824)) ([2fd7487](https://github.com/yschimke/compose-preview-server/commit/2fd74872fa3493ef224e78860c54e40c305b5ca2))
* **ui-builder:** keep the store's message off status.json, and regenerate the ABI dump ([#833](https://github.com/yschimke/compose-preview-server/issues/833)) ([d7af60b](https://github.com/yschimke/compose-preview-server/commit/d7af60baf0baed417aea604d90dceb7b7a36770a))
* **ui-builder:** write the catalog re-pin through, so a synthesised source can be retired ([#832](https://github.com/yschimke/compose-preview-server/issues/832)) ([de661d0](https://github.com/yschimke/compose-preview-server/commit/de661d0ad62a2844371a77c3a3125be032fec4a2))
* unbreak main's visual harness ([#812](https://github.com/yschimke/compose-preview-server/issues/812)), re-pin stored designs ([#818](https://github.com/yschimke/compose-preview-server/issues/818)), make the two ktfmt gates agree ([#822](https://github.com/yschimke/compose-preview-server/issues/822)) ([#828](https://github.com/yschimke/compose-preview-server/issues/828)) ([d5e5bd4](https://github.com/yschimke/compose-preview-server/commit/d5e5bd434b4e1788bc49fc939a11034b9285ba18))

## [3.27.0](https://github.com/yschimke/compose-preview-server/compare/v3.26.0...v3.27.0) (2026-09-13)


### Features

* **ci:** a baseline refresh that survives a fast merge ([#809](https://github.com/yschimke/compose-preview-server/issues/809)) ([4fdf64c](https://github.com/yschimke/compose-preview-server/commit/4fdf64c6aac4843313d80e5c8860f2cbeb632aa1))
* **ui-builder:** serve m3-catalog from its published catalog ([#815](https://github.com/yschimke/compose-preview-server/issues/815)) ([9eb9475](https://github.com/yschimke/compose-preview-server/commit/9eb9475e29e2a49235bf6038b93a72d3fe745d6e))
* **ui-builder:** serve wear-m3 from its published catalog ([#807](https://github.com/yschimke/compose-preview-server/issues/807)) ([70a5c0b](https://github.com/yschimke/compose-preview-server/commit/70a5c0be12fed894c178d4c3b85543d54cf985fb))


### Bug Fixes

* **ci:** never publish baselines rendered from a rejected pull request ([#810](https://github.com/yschimke/compose-preview-server/issues/810)) ([4d7769f](https://github.com/yschimke/compose-preview-server/commit/4d7769fbeb425c740a32f8f8937fe256b9b1a797))
* **harness:** draw the real SupportingPaneScaffold in the Jetcaster oracle ([#806](https://github.com/yschimke/compose-preview-server/issues/806)) ([5d89429](https://github.com/yschimke/compose-preview-server/commit/5d894293f5f17cfda6297b966ed2ec4b8bcac826))
* **harness:** measure the collapsed supporting pane, and keep the rejected renders ([#802](https://github.com/yschimke/compose-preview-server/issues/802)) ([c52a366](https://github.com/yschimke/compose-preview-server/commit/c52a366989053ae56a6cc69e3bc2d6a8a33f2ed5))
* **harness:** re-capture the Jetcaster reference baseline after [#806](https://github.com/yschimke/compose-preview-server/issues/806) ([#808](https://github.com/yschimke/compose-preview-server/issues/808)) ([4309fc7](https://github.com/yschimke/compose-preview-server/commit/4309fc753648e629dba2262de2860892c737d271))
* **harness:** refresh the two stale Jetcaster baselines, and say which runner captured them ([#805](https://github.com/yschimke/compose-preview-server/issues/805)) ([4a57940](https://github.com/yschimke/compose-preview-server/commit/4a57940dacd7d83100d10e760e6810d603d08a23))
* **ui-builder:** gate the render bundle on the coordinates the renderer needs ([#813](https://github.com/yschimke/compose-preview-server/issues/813)) ([ce904d9](https://github.com/yschimke/compose-preview-server/commit/ce904d94ee080ee71e6dfe3145faa50eca9adb05))
* **ui-builder:** repair the render-bundle gate, and record what it found ([#814](https://github.com/yschimke/compose-preview-server/issues/814)) ([f383297](https://github.com/yschimke/compose-preview-server/commit/f3832971836e34fe497246b50d2278fca8b77537))

## [3.26.0](https://github.com/yschimke/compose-preview-server/compare/v3.25.0...v3.26.0) (2026-09-12)


### Features

* serve the two Glimmer catalogs on preview.coo.ee ([#778](https://github.com/yschimke/compose-preview-server/issues/778)) ([75d793b](https://github.com/yschimke/compose-preview-server/commit/75d793b20c48047829e28e0947917c6e8062f3d6))
* stop publishing to Maven Central, and ship only the release archives (breaking) ([#794](https://github.com/yschimke/compose-preview-server/issues/794)) ([3c074dd](https://github.com/yschimke/compose-preview-server/commit/3c074dde50edf00cba454d4f9da55318dda02354))
* **ui-builder:** draw the real SupportingPaneScaffold in every constrained frame ([#788](https://github.com/yschimke/compose-preview-server/issues/788)) ([e88af70](https://github.com/yschimke/compose-preview-server/commit/e88af70908502d697390f809bab027535edd394f))
* **ui-builder:** make the workspace panes three switches, not a ladder ([#770](https://github.com/yschimke/compose-preview-server/issues/770)) ([64c2420](https://github.com/yschimke/compose-preview-server/commit/64c242078de32a1b43dc4b63976268acc0acda34))
* **ui-builder:** serve remote-m3 from its published catalog ([#797](https://github.com/yschimke/compose-preview-server/issues/797)) ([1c160ad](https://github.com/yschimke/compose-preview-server/commit/1c160ade06c7b9bf939c4a442e44c93ef48eec12))
* **ui-builder:** serve wear-m3 in the packaged deployment again ([#791](https://github.com/yschimke/compose-preview-server/issues/791)) ([3b2474a](https://github.com/yschimke/compose-preview-server/commit/3b2474a7bcf56dbf5fdad80911bbcb41d48d584b))
* **ui-builder:** stream the native pane, live on Android ([#772](https://github.com/yschimke/compose-preview-server/issues/772)) ([eddb131](https://github.com/yschimke/compose-preview-server/commit/eddb131817659c36af2b49001dcdaf978dff1973))


### Bug Fixes

* **deploy:** leave the theme optimizer headroom when deriving live seats ([#771](https://github.com/yschimke/compose-preview-server/issues/771)) ([db6e821](https://github.com/yschimke/compose-preview-server/commit/db6e82150a3e94edebbc28f6a2e88633cff7a5a9))
* **deploy:** reap orphans by running an init as PID 1 ([#766](https://github.com/yschimke/compose-preview-server/issues/766)) ([e000185](https://github.com/yschimke/compose-preview-server/commit/e000185ba92af9412ae11064ac128cbfb86bb71a))
* **deps:** update compose-ai-tools to v2.11.1 ([#784](https://github.com/yschimke/compose-preview-server/issues/784)) ([9e2a458](https://github.com/yschimke/compose-preview-server/commit/9e2a458a9ae0edbe6d14f7ee05db0586bd11859b))
* **deps:** update compose-preview-daemon to v3.4.3 ([#781](https://github.com/yschimke/compose-preview-server/issues/781)) ([0fe9206](https://github.com/yschimke/compose-preview-server/commit/0fe92069c1329e84883cbd2b78aa1ecddbd5b8b1))
* **deps:** update dependency ee.schimke.composeai:rc-player-compose to v1.61.1 ([#785](https://github.com/yschimke/compose-preview-server/issues/785)) ([7d2dd61](https://github.com/yschimke/compose-preview-server/commit/7d2dd61764be18849fff35a76bffc8673d14852f))
* **deps:** update dependency org.jetbrains.kotlinx:kotlinx-coroutines-test to v1.11.0 ([#786](https://github.com/yschimke/compose-preview-server/issues/786)) ([6b19acd](https://github.com/yschimke/compose-preview-server/commit/6b19acd8b10e674482d4ef1cafa2ccfc88afc0c4))
* **serve:** name a back-link directory after the catalog it comes from ([#760](https://github.com/yschimke/compose-preview-server/issues/760)) ([26dc57a](https://github.com/yschimke/compose-preview-server/commit/26dc57a20964ea9eda0faaac7864321ccca4bc49))
* **serve:** name motion rows by the render, and follow the tree's render set ([#765](https://github.com/yschimke/compose-preview-server/issues/765)) ([6f15170](https://github.com/yschimke/compose-preview-server/commit/6f15170f18aa6853f3d1e388be0eb65855a127a3))
* **serve:** put a samples page's code beside the render's card, not inside it ([#768](https://github.com/yschimke/compose-preview-server/issues/768)) ([6f6ca2d](https://github.com/yschimke/compose-preview-server/commit/6f6ca2de521854f92356222cc980a4171b6bfd7b))
* **ui-builder:** gate the adaptive export, and stop a supporting-only design drawing blank ([#789](https://github.com/yschimke/compose-preview-server/issues/789)) ([f2125a0](https://github.com/yschimke/compose-preview-server/commit/f2125a0e2145a34c136e897eb3d208c13e194b0a))
* **ui-builder:** guard the semantic-loop export test on the build feature ([#798](https://github.com/yschimke/compose-preview-server/issues/798)) ([af1de38](https://github.com/yschimke/compose-preview-server/commit/af1de384b2b3aa5d985ecfee7af0788ed26e4b3b))
* **ui-builder:** make the export tests read the build feature they depend on ([#792](https://github.com/yschimke/compose-preview-server/issues/792)) ([637deae](https://github.com/yschimke/compose-preview-server/commit/637deae5857e59248c57587c8cada4e3fde37f0e))
* **ui-builder:** re-capture the remote-m3 published fixture ([#793](https://github.com/yschimke/compose-preview-server/issues/793)) ([de0079b](https://github.com/yschimke/compose-preview-server/commit/de0079b1230256e64f5ddba89bd0ffcedb74f727))
* **ui-builder:** re-capture wear-m3 after the collisions were fixed at source ([#776](https://github.com/yschimke/compose-preview-server/issues/776)) ([8198f28](https://github.com/yschimke/compose-preview-server/commit/8198f28c0413ab1b4cc0725f82b340cb4ca76553))
* **ui-builder:** re-pin wear-m3's shelf exemption, and capture its published catalog ([#767](https://github.com/yschimke/compose-preview-server/issues/767)) ([4ebc947](https://github.com/yschimke/compose-preview-server/commit/4ebc94723ce73693977001ed79e8395848c44a73))
* **ui-builder:** read the build gate, not the vocabulary probe, in the export golden ([#799](https://github.com/yschimke/compose-preview-server/issues/799)) ([c2458e4](https://github.com/yschimke/compose-preview-server/commit/c2458e4b433535fb3d5a59e7be896de34993199f))
* **ui-builder:** review wear-m3's 23 component differences, and correct a wrong note ([#773](https://github.com/yschimke/compose-preview-server/issues/773)) ([e6568dd](https://github.com/yschimke/compose-preview-server/commit/e6568dda5310a3779e421ef79008e6eda9d4ea59))

## [3.25.0](https://github.com/yschimke/compose-preview-server/compare/v3.24.0...v3.25.0) (2026-09-11)


### Features

* **deploy:** serve the AndroidX samples catalogs, unlisted ([#752](https://github.com/yschimke/compose-preview-server/issues/752)) ([47bade9](https://github.com/yschimke/compose-preview-server/commit/47bade9147b859fecf80676e8082b7aff1980f62))
* **serve:** a samples page role, declared by the catalog ([#757](https://github.com/yschimke/compose-preview-server/issues/757)) ([3a79626](https://github.com/yschimke/compose-preview-server/commit/3a79626a0845f7f11685955b92010a954932cfff))
* **serve:** component directories in the viewer drawer subtree ([#755](https://github.com/yschimke/compose-preview-server/issues/755)) ([4960207](https://github.com/yschimke/compose-preview-server/commit/4960207a129ca27ed09edb0ba0148f340ea98bf3))
* **serve:** derive the back-link from a sample to the component it explains ([#759](https://github.com/yschimke/compose-preview-server/issues/759)) ([96d6c71](https://github.com/yschimke/compose-preview-server/commit/96d6c71d7c62c072a208d4e013eea76310fd8a28))
* **serve:** migrate stored icon keys to Material Symbols names ([#741](https://github.com/yschimke/compose-preview-server/issues/741)) ([449a4df](https://github.com/yschimke/compose-preview-server/commit/449a4df68b154baf57221d3a2f7e59114ea5c8da))
* **serve:** read a component's `related` catalogs ([#754](https://github.com/yschimke/compose-preview-server/issues/754)) ([93a66ba](https://github.com/yschimke/compose-preview-server/commit/93a66baf92efe29bb358921a446f85d3c58fb230))
* **serve:** read the child bound a builtin slot declares ([#747](https://github.com/yschimke/compose-preview-server/issues/747)) ([c42ae8d](https://github.com/yschimke/compose-preview-server/commit/c42ae8da02b2ca75aa938ef264ec15314d33245e))
* **serve:** resolve Material Symbols outlines from the pinned variable font ([#738](https://github.com/yschimke/compose-preview-server/issues/738)) ([6d4c220](https://github.com/yschimke/compose-preview-server/commit/6d4c220bf938ec7df2a341023a8051f9c37d6b94))
* **ui-builder:** carry resolved icon outlines in the design ([#745](https://github.com/yschimke/compose-preview-server/issues/745)) ([8f75dfa](https://github.com/yschimke/compose-preview-server/commit/8f75dfa217c732e40f31d1da124d59759cbe6fe4))
* **ui-builder:** gate stateful Remote authoring behind a build flag ([#708](https://github.com/yschimke/compose-preview-server/issues/708)) ([3383250](https://github.com/yschimke/compose-preview-server/commit/338325014009a5be391151de7696c5373ccabd1f))


### Bug Fixes

* **deps:** update compose-ai-tools ([#739](https://github.com/yschimke/compose-preview-server/issues/739)) ([7566d21](https://github.com/yschimke/compose-preview-server/commit/7566d2190332608bd22e3e162e887091dbc599d7))
* **deps:** update compose-ai-tools ([#749](https://github.com/yschimke/compose-preview-server/issues/749)) ([9917f6b](https://github.com/yschimke/compose-preview-server/commit/9917f6bf856c36bd3f0f2050a455aa57f029be5b))
* **deps:** update compose-multiplatform to v1.12.0 ([#731](https://github.com/yschimke/compose-preview-server/issues/731)) ([7b64d91](https://github.com/yschimke/compose-preview-server/commit/7b64d91d0866e07eac03f068b36010995d67dac6))
* **deps:** update compose-preview-contracts to v2.17.0 ([#740](https://github.com/yschimke/compose-preview-server/issues/740)) ([2efd59d](https://github.com/yschimke/compose-preview-server/commit/2efd59d454111616fc19f126e0aaf760e93cc2af))
* **playground:** reject android catalogs without the SDK ([#750](https://github.com/yschimke/compose-preview-server/issues/750)) ([c1f1349](https://github.com/yschimke/compose-preview-server/commit/c1f13498687baac2828c92341627d38beed52a19))
* preserve live frame aspect after decode ([#751](https://github.com/yschimke/compose-preview-server/issues/751)) ([e2a559f](https://github.com/yschimke/compose-preview-server/commit/e2a559fbf2d46a07a606672d91ef5c9fe2af9029))
* **release:** retry apt index updates during mirror sync ([#732](https://github.com/yschimke/compose-preview-server/issues/732)) ([337b963](https://github.com/yschimke/compose-preview-server/commit/337b96381ee5fa95d99865339e6490a5938c52d3))
* **serve:** make the fixture command work and the two-tone note true ([#743](https://github.com/yschimke/compose-preview-server/issues/743)) ([f102040](https://github.com/yschimke/compose-preview-server/commit/f10204078b8acf5dd5da1df9db39acc6b7e82eea))
* **serve:** migrate the icon aliases and the baked-in fills correctly ([#742](https://github.com/yschimke/compose-preview-server/issues/742)) ([8b1c92d](https://github.com/yschimke/compose-preview-server/commit/8b1c92dc46ae2bd8f464f433c297fa2e57a8b06c))
* **server:** register an extensions storage before every PSI parse ([#728](https://github.com/yschimke/compose-preview-server/issues/728)) ([60a2d23](https://github.com/yschimke/compose-preview-server/commit/60a2d2394fe205745001e5617c44bbfcacf5f512))
* **ui-builder:** capture a component with the catalog's ids in scope ([#734](https://github.com/yschimke/compose-preview-server/issues/734)) ([7012a87](https://github.com/yschimke/compose-preview-server/commit/7012a87ad1a59000be1b7f4514cb1314e8bbb645))
* **ui-builder:** drive the SVG recorder's frames on Compose 1.12.0 ([#735](https://github.com/yschimke/compose-preview-server/issues/735)) ([bade1a8](https://github.com/yschimke/compose-preview-server/commit/bade1a8594f9cf7641aebbad8be54e8feeedf2f8))
* **ui-builder:** resolve outlines on the accepted document, and name icons by name ([#746](https://github.com/yschimke/compose-preview-server/issues/746)) ([29f0d2c](https://github.com/yschimke/compose-preview-server/commit/29f0d2cf45099e33948a2a44fb464c1d5f24c02a))
* **ui-builder:** serve the export's record to the browser's code pane ([#730](https://github.com/yschimke/compose-preview-server/issues/730)) ([ce3b1d4](https://github.com/yschimke/compose-preview-server/commit/ce3b1d4af6cfc206eaca2b90364bf4cbf0f7576e))
* unstick main from the remaining Compose 1.12.0 fallout ([#737](https://github.com/yschimke/compose-preview-server/issues/737)) ([5334e35](https://github.com/yschimke/compose-preview-server/commit/5334e3578383af7d2c529e5ac51f950f020688a9))

## [3.24.0](https://github.com/yschimke/compose-preview-server/compare/v3.23.0...v3.24.0) (2026-09-11)


### Features

* **serve:** report when a design's shared components have moved ([#702](https://github.com/yschimke/compose-preview-server/issues/702)) ([46b1b8f](https://github.com/yschimke/compose-preview-server/commit/46b1b8f6b6f7ed5aa35e40174745d33ba2effc8c))
* **serve:** serve a captured Remote Compose document as JSON ([#698](https://github.com/yschimke/compose-preview-server/issues/698)) ([596362c](https://github.com/yschimke/compose-preview-server/commit/596362c9db1e9fd90914befabfeff3f26f5a2821))
* **ui-builder:** expose complete Material icon catalog ([#710](https://github.com/yschimke/compose-preview-server/issues/710)) ([9f8a1e3](https://github.com/yschimke/compose-preview-server/commit/9f8a1e373d8c3602e3839dc01ab351b212eb3b90))
* **ui-builder:** finish the m3 and remote-m3 cutover, and unstick main ([#713](https://github.com/yschimke/compose-preview-server/issues/713)) ([9df971c](https://github.com/yschimke/compose-preview-server/commit/9df971cbbeaf7b54e49808e20b818457c39185a1))
* **ui-builder:** let a design already open declare, place and drop a component ([#712](https://github.com/yschimke/compose-preview-server/issues/712)) ([5977571](https://github.com/yschimke/compose-preview-server/commit/59775718dea7ef375017e66fdd61f68edd8c55cf))
* **ui-builder:** make a published m3 catalog exportable — 83 of 110, from none ([#703](https://github.com/yschimke/compose-preview-server/issues/703)) ([e82cbcf](https://github.com/yschimke/compose-preview-server/commit/e82cbcfed7fdd7e038c47c05c5e4c6bb70be3d6f))


### Bug Fixes

* **build:** name composePreviewBundle after the plugin registers it ([#725](https://github.com/yschimke/compose-preview-server/issues/725)) ([d945fc8](https://github.com/yschimke/compose-preview-server/commit/d945fc8e62a1062baaf825e83ed857dedc20073e))
* **build:** refresh the usage-source-psi vendor for Kotlin 2.4.20 ([#722](https://github.com/yschimke/compose-preview-server/issues/722)) ([641583f](https://github.com/yschimke/compose-preview-server/commit/641583fc642dbbb44c1ba065a31d930c8131c063))
* **deps:** update compose-ai-tools to v2.8.0 ([#723](https://github.com/yschimke/compose-preview-server/issues/723)) ([01027b3](https://github.com/yschimke/compose-preview-server/commit/01027b3249de54a17a244300a6f122984f0d5ede))
* **deps:** update compose-ai-tools to v3.2.0 ([#718](https://github.com/yschimke/compose-preview-server/issues/718)) ([7ff39bf](https://github.com/yschimke/compose-preview-server/commit/7ff39bfed59117d0d9c1bd691feb1dd865cb3eb5))
* **deps:** update dependency ee.schimke.composeai:rc-player-compose to v1.60.2 ([#716](https://github.com/yschimke/compose-preview-server/issues/716)) ([b38bb5f](https://github.com/yschimke/compose-preview-server/commit/b38bb5fb237b960b4991ab34be1650d59bdbeb1a))
* **deps:** update kotlin to v2.4.20 ([#717](https://github.com/yschimke/compose-preview-server/issues/717)) ([2df9e30](https://github.com/yschimke/compose-preview-server/commit/2df9e30fc26d8ef940e1cbd6cf838d5f684aef34))
* **mcp:** construct RenderResult with the artifact daemon 3.2.0 expects ([#724](https://github.com/yschimke/compose-preview-server/issues/724)) ([1ff112c](https://github.com/yschimke/compose-preview-server/commit/1ff112c9aad5cd4cd8a8195b3ab84dbd52409526))
* **playground:** report the compiler's actual error, not "compilation failed" ([#709](https://github.com/yschimke/compose-preview-server/issues/709)) ([f8dc0bf](https://github.com/yschimke/compose-preview-server/commit/f8dc0bfcd6f247ff53126014e1ae794d5a51494e))
* **preview:** align comparison and editor controls ([#700](https://github.com/yschimke/compose-preview-server/issues/700)) ([dc537cf](https://github.com/yschimke/compose-preview-server/commit/dc537cf37b8df6be9b8b95864385fb01768176d0))
* **serve:** align preview comparison controls ([#701](https://github.com/yschimke/compose-preview-server/issues/701)) ([51bb950](https://github.com/yschimke/compose-preview-server/commit/51bb95033be5bc79c8ab96588c6bd393be6a77db))
* **serve:** score the displayed preview frame ([#704](https://github.com/yschimke/compose-preview-server/issues/704)) ([bcdc524](https://github.com/yschimke/compose-preview-server/commit/bcdc524e3365aa8b493c0b68c329225d6c35bd95))
* **ui-builder:** a component root is not a second parent of its own body ([#720](https://github.com/yschimke/compose-preview-server/issues/720)) ([9f1277d](https://github.com/yschimke/compose-preview-server/commit/9f1277d540b0369c92f835875cb6e864e9006a87))
* **ui-builder:** feed the drift report to the editor and stop calling it a blocker ([#705](https://github.com/yschimke/compose-preview-server/issues/705)) ([df8c8ed](https://github.com/yschimke/compose-preview-server/commit/df8c8ed249aa53ac667cb9e279f6316bddea864a))
* **ui-builder:** fit full icon catalog in CI ([#711](https://github.com/yschimke/compose-preview-server/issues/711)) ([e9080e5](https://github.com/yschimke/compose-preview-server/commit/e9080e50d064293f7482d35c25560b6effa7b913))
* **ui-builder:** hold a component placement to the body it draws ([#715](https://github.com/yschimke/compose-preview-server/issues/715)) ([228304f](https://github.com/yschimke/compose-preview-server/commit/228304fd92039b06bed57e06ff4d6c4a05e88e15))
* **ui-builder:** name a component the canvas cannot draw, don't call it an error ([#727](https://github.com/yschimke/compose-preview-server/issues/727)) ([12819a9](https://github.com/yschimke/compose-preview-server/commit/12819a96fc6438dc8a13638f202ab71aae06df2f))
* **ui-builder:** the root-surface notice is not an export refusal either ([#707](https://github.com/yschimke/compose-preview-server/issues/707)) ([f9b24c0](https://github.com/yschimke/compose-preview-server/commit/f9b24c093338d16a5802bfc1b18ebf06f55e7cbb))
* **ui-builder:** version-check a published record, restore nativePreview's ABI, and fix the gate that missed it ([#693](https://github.com/yschimke/compose-preview-server/issues/693)) ([9fe0b62](https://github.com/yschimke/compose-preview-server/commit/9fe0b6297496bdee1d43916c71ddbf62126cec53))

## [3.23.0](https://github.com/yschimke/compose-preview-server/compare/v3.22.0...v3.23.0) (2026-09-10)


### Features

* **serve:** put the component library behind the door a palette can open ([#692](https://github.com/yschimke/compose-preview-server/issues/692)) ([8b47d21](https://github.com/yschimke/compose-preview-server/commit/8b47d21310da88eec4037e006561b910ef9b100e))
* **serve:** read the components a project shares between its designs ([#685](https://github.com/yschimke/compose-preview-server/issues/685)) ([0e2b24f](https://github.com/yschimke/compose-preview-server/commit/0e2b24f52551dba7014314f847b37d3aba2805ba))
* **ui-builder:** a Remote design's actions and placements, and five findings from [#686](https://github.com/yschimke/compose-preview-server/issues/686)'s review ([#690](https://github.com/yschimke/compose-preview-server/issues/690)) ([36d97e9](https://github.com/yschimke/compose-preview-server/commit/36d97e9c10072fd1b63ffc0592619f2b292aefe1))
* **ui-builder:** reach the Remote record fallback, and check the two m3 fields nothing checked ([#691](https://github.com/yschimke/compose-preview-server/issues/691)) ([87e1c59](https://github.com/yschimke/compose-preview-server/commit/87e1c594668559dca7a25483e3dbde718336d27c))
* **ui-builder:** write a Remote component from its record, and measure what the shelf exports ([#686](https://github.com/yschimke/compose-preview-server/issues/686)) ([fb8e1a2](https://github.com/yschimke/compose-preview-server/commit/fb8e1a2afd7f8ee7e91783d50fc5c393d72363f2))


### Bug Fixes

* **deps:** update compose-ai-tools to v2.5.0 ([#684](https://github.com/yschimke/compose-preview-server/issues/684)) ([47529b3](https://github.com/yschimke/compose-preview-server/commit/47529b3ca07258120f644b7fce62cbf38342c79e))
* **deps:** update dependency ee.schimke.composeai:rc-player-compose to v1.60.1 ([#682](https://github.com/yschimke/compose-preview-server/issues/682)) ([c2d0850](https://github.com/yschimke/compose-preview-server/commit/c2d08503df77cff75203044a03b6c10b7f25bcdc))
* **serve:** refuse a cyclic symbol, and search every source a system has ([#688](https://github.com/yschimke/compose-preview-server/issues/688)) ([53f1ee2](https://github.com/yschimke/compose-preview-server/commit/53f1ee2b57e2c7718e498b15a058fff1b3ac42cd))
* **ui-builder:** make remote component picker visual ([#671](https://github.com/yschimke/compose-preview-server/issues/671)) ([52ed06f](https://github.com/yschimke/compose-preview-server/commit/52ed06f7b39cdf261f4387380fbbf3272b794cae))
* **ui-builder:** the loop export's six holes, and which lane it is in ([#672](https://github.com/yschimke/compose-preview-server/issues/672)) ([74ead61](https://github.com/yschimke/compose-preview-server/commit/74ead617f01106b15f2cfcce9b2a451e810e9dcb))


### Performance Improvements

* **serve:** keep warm Android sandbox workers for catalog daemons to adopt ([#677](https://github.com/yschimke/compose-preview-server/issues/677)) ([e97a0a4](https://github.com/yschimke/compose-preview-server/commit/e97a0a4c3e3631662531f953c634b5b4b4bf8610))

## [3.22.0](https://github.com/yschimke/compose-preview-server/compare/v3.21.0...v3.22.0) (2026-09-09)


### Features

* fold identical sibling runs into one repeat in the Compose export ([#647](https://github.com/yschimke/compose-preview-server/issues/647)) ([bf8e725](https://github.com/yschimke/compose-preview-server/commit/bf8e725fa4b55b214fded13504aaca7b13b019da))
* **ui-builder:** draw a component placed more than once ([#662](https://github.com/yschimke/compose-preview-server/issues/662)) ([f2bb2f9](https://github.com/yschimke/compose-preview-server/commit/f2bb2f9e504933b48d716608b38a9e98ec5615cb))
* **ui-builder:** draw a loop over the design's own rows ([#667](https://github.com/yschimke/compose-preview-server/issues/667)) ([8486e02](https://github.com/yschimke/compose-preview-server/commit/8486e0244ee9bfd9bf6724140aff5f3d1039d6f4))
* **ui-builder:** draw the history as revision thumbnails, and compare two of them ([#658](https://github.com/yschimke/compose-preview-server/issues/658)) ([4ae2423](https://github.com/yschimke/compose-preview-server/commit/4ae24231ebca2997bcdc47f35b7be911313494a2))
* **ui-builder:** export a loop as its rows and one forEach ([#670](https://github.com/yschimke/compose-preview-server/issues/670)) ([2bb9d07](https://github.com/yschimke/compose-preview-server/commit/2bb9d07cc302684384fcf772b4796a8bc158feb8))
* **ui-builder:** export a placed component as its own composable ([#665](https://github.com/yschimke/compose-preview-server/issues/665)) ([a45b19b](https://github.com/yschimke/compose-preview-server/commit/a45b19b6ad3bbafd4df3528c963d0f901a32d3f0))
* **ui-builder:** let a catalog state its own vocabulary, not just its ids ([#664](https://github.com/yschimke/compose-preview-server/issues/664)) ([07a5c8a](https://github.com/yschimke/compose-preview-server/commit/07a5c8a41c6b7c24558c96fc750e2c65c6520616))
* **ui-builder:** let a tab row be clicked, on the canvas and in the export ([#659](https://github.com/yschimke/compose-preview-server/issues/659)) ([11e3b55](https://github.com/yschimke/compose-preview-server/commit/11e3b55c63f23db6d823854548d9e4111a298678))
* **ui-builder:** measure the canvas against instance paths, not node ids ([#661](https://github.com/yschimke/compose-preview-server/issues/661)) ([02bccf3](https://github.com/yschimke/compose-preview-server/commit/02bccf337bdd0a5ad3a67f1c83278a0b50a7177e))


### Bug Fixes

* **design:** refuse a sibling lane the sheet carries no renders for ([#651](https://github.com/yschimke/compose-preview-server/issues/651)) ([32fe89b](https://github.com/yschimke/compose-preview-server/commit/32fe89b34b6f562f0ddd1beaa0e5b15c4c135164))
* **serve:** carry the token through the builder redirect, and stop opening a builder that failed ([#645](https://github.com/yschimke/compose-preview-server/issues/645)) ([d629fb6](https://github.com/yschimke/compose-preview-server/commit/d629fb605b6783bd93e05afece51906641e73055))
* **serve:** compare against the source the chip names, and say which one it is ([#648](https://github.com/yschimke/compose-preview-server/issues/648)) ([6ad6eb1](https://github.com/yschimke/compose-preview-server/commit/6ad6eb1edcf48ac54d177ba7fb2a831963e6166a))
* **serve:** finish a Back that only reframes, and carry the picked source across the strip ([#650](https://github.com/yschimke/compose-preview-server/issues/650)) ([d8ac29e](https://github.com/yschimke/compose-preview-server/commit/d8ac29eaaed0e84eee2ad0ea0f94a756b7b1aa98))
* **serve:** keep the moved stage toggles reachable, and withhold them where they do nothing ([#649](https://github.com/yschimke/compose-preview-server/issues/649)) ([e66771e](https://github.com/yschimke/compose-preview-server/commit/e66771e216f31e901823fcd284645deb5da2e3b2))
* **serve:** open the comparisons menu as a sheet on a phone, where the row clips it ([#646](https://github.com/yschimke/compose-preview-server/issues/646)) ([76188d9](https://github.com/yschimke/compose-preview-server/commit/76188d91b79cee575055a52acc7b0a0e5b72a588))
* **serve:** rehydrate the inspect layers on Back/Forward ([#652](https://github.com/yschimke/compose-preview-server/issues/652)) ([a854968](https://github.com/yschimke/compose-preview-server/commit/a854968e6bcee1ee19e8a39d73699e108128bc2d))
* **ui-builder:** decode before comparing, rather than patching one bad shape at a time ([#656](https://github.com/yschimke/compose-preview-server/issues/656)) ([5195a0e](https://github.com/yschimke/compose-preview-server/commit/5195a0edd93fae34edb7802de9181397596e2d93))
* **ui-builder:** refuse a published catalog whose ids collide in bulk, and compare ids in the gate ([#655](https://github.com/yschimke/compose-preview-server/issues/655)) ([4ca275b](https://github.com/yschimke/compose-preview-server/commit/4ca275b6127c24694cae4a9b92f77efbdb64469d))
* **ui-builder:** refuse the component exports that would not compile ([#666](https://github.com/yschimke/compose-preview-server/issues/666)) ([4cd7ef0](https://github.com/yschimke/compose-preview-server/commit/4cd7ef0debfdfd043d5848e648f5f742b67eb6ae))
* **ui-builder:** refuse what the editor cannot author, and give a shelf its place ([#668](https://github.com/yschimke/compose-preview-server/issues/668)) ([0a4093f](https://github.com/yschimke/compose-preview-server/commit/0a4093f98aa6f180b5aa506db764da4c6b9d707f))

## [3.21.0](https://github.com/yschimke/compose-preview-server/compare/v3.20.0...v3.21.0) (2026-09-09)


### Bug Fixes

* **deploy:** stage the Skiko native the cmp-jvm player links against ([#640](https://github.com/yschimke/compose-preview-server/issues/640)) ([d8ff81c](https://github.com/yschimke/compose-preview-server/commit/d8ff81ceef08a0eec3aa74092ef3e85d404a255c))
* **serve:** keep a builder failure from killing a serving host, and refuse --catalog-source-root ([#642](https://github.com/yschimke/compose-preview-server/issues/642)) ([443f65a](https://github.com/yschimke/compose-preview-server/commit/443f65a00748c0bbb2a501f63ab8bd230b4cd9b5))
* **serve:** make ui --no-project self-contained, and let it export ([#639](https://github.com/yschimke/compose-preview-server/issues/639)) ([39dc4de](https://github.com/yschimke/compose-preview-server/commit/39dc4de14372fd09544de6bd824f18236d59c4ce))
* **ui-builder:** cover the accepted window with conflict history, and keep undo targets ([#637](https://github.com/yschimke/compose-preview-server/issues/637)) ([0697fc9](https://github.com/yschimke/compose-preview-server/commit/0697fc91845e1b23e1d1c989394b9b7e9e37abe0))

## [3.20.0](https://github.com/yschimke/compose-preview-server/compare/v3.19.0...v3.20.0) (2026-09-09)


### Features

* give the spec source, the vector lane and the sheet controls permalinks ([#594](https://github.com/yschimke/compose-preview-server/issues/594)) ([6c892e8](https://github.com/yschimke/compose-preview-server/commit/6c892e85da32ed0456aac25b86fb2eb3e805b487))
* **serve:** count this container's subprocesses on /status ([#604](https://github.com/yschimke/compose-preview-server/issues/604)) ([307d717](https://github.com/yschimke/compose-preview-server/commit/307d717bb650af83ec5e42693bf2b408d93af6cc))
* **ui-builder:** a board node for several items, and variant panes beside the design ([#600](https://github.com/yschimke/compose-preview-server/issues/600)) ([ec307ed](https://github.com/yschimke/compose-preview-server/commit/ec307ed363d48363db968d2e916b965945994a1a))
* **ui-builder:** carry a design's chat thread on its comment notifications ([#608](https://github.com/yschimke/compose-preview-server/issues/608)) ([a0f3ec8](https://github.com/yschimke/compose-preview-server/commit/a0f3ec88ac73b81dbea494588eda9dc56a15028a))
* **ui-builder:** draw the rectangular host container on the canvas and the native pane ([#605](https://github.com/yschimke/compose-preview-server/issues/605)) ([e18e651](https://github.com/yschimke/compose-preview-server/commit/e18e651be1e738850374c4a0d7327a94cd1ca0c6))
* **ui-builder:** draw the round host container too ([#609](https://github.com/yschimke/compose-preview-server/issues/609)) ([de68b15](https://github.com/yschimke/compose-preview-server/commit/de68b150ecbf4a33ddd19412e203ae5ee3b953eb))
* **ui-builder:** freeze the synthesised catalogs and gate a catalog's readiness ([#596](https://github.com/yschimke/compose-preview-server/issues/596)) ([7488865](https://github.com/yschimke/compose-preview-server/commit/74888653ab532671ff174cd464b8bf9077f1c3ac))
* **ui-builder:** generate the rectangular widget preview beside the squircle ([#597](https://github.com/yschimke/compose-preview-server/issues/597)) ([ffedcf4](https://github.com/yschimke/compose-preview-server/commit/ffedcf4d193f46b45c6ab57d8a38d87e69017a26))
* **ui-builder:** keep a links record beside each design ([#598](https://github.com/yschimke/compose-preview-server/issues/598)) ([5d878cb](https://github.com/yschimke/compose-preview-server/commit/5d878cb2051f0f1509054b27337ff81ec060fcd5))
* **ui-builder:** keep designs in the browser, edit them offline, and sync them back ([#536](https://github.com/yschimke/compose-preview-server/issues/536)) ([be96931](https://github.com/yschimke/compose-preview-server/commit/be96931eecfdf961c8a6061725f3b2ca448d2e5b))
* **ui-builder:** let a design URL name a revision, node and thread ([#602](https://github.com/yschimke/compose-preview-server/issues/602)) ([8aa45f4](https://github.com/yschimke/compose-preview-server/commit/8aa45f4335aa6b54b700b2ebc897c9308cbbf2cc))
* **ui-builder:** post comment activity to an outbound webhook ([#599](https://github.com/yschimke/compose-preview-server/issues/599)) ([0203f0b](https://github.com/yschimke/compose-preview-server/commit/0203f0b04066e620a44440be8135679c3651d64f))
* **ui-builder:** say why an Add beside is refused, on the row that refuses ([#607](https://github.com/yschimke/compose-preview-server/issues/607)) ([410dfa3](https://github.com/yschimke/compose-preview-server/commit/410dfa364c670df58eb2935ddca697bf8ab122d9))
* **ui-builder:** serve a catalog from its own published ui-builder.json ([#610](https://github.com/yschimke/compose-preview-server/issues/610)) ([a1d681d](https://github.com/yschimke/compose-preview-server/commit/a1d681df6f69bfece18a0d3f141e3c1b3541b60f))
* **ui-builder:** store designs per design, so an edit stops rewriting all of them ([#601](https://github.com/yschimke/compose-preview-server/issues/601)) ([c5698a6](https://github.com/yschimke/compose-preview-server/commit/c5698a69a257a969fcfaf2342e33543e4a4132e0))
* **ui-builder:** take wear-m3 out of the default allowlist, add a lever to flip it ([#628](https://github.com/yschimke/compose-preview-server/issues/628)) ([0f9d0d0](https://github.com/yschimke/compose-preview-server/commit/0f9d0d090f3c0e65c1a4881a11e685dfc3da331d))


### Bug Fixes

* **build:** match wasm producer tasks case-insensitively so main goes green ([#631](https://github.com/yschimke/compose-preview-server/issues/631)) ([5c5ea2d](https://github.com/yschimke/compose-preview-server/commit/5c5ea2d90324ef593e04891e3fb4a99ad64dd02f))
* **build:** order composePreviewBundle after the wasm producers too ([#632](https://github.com/yschimke/compose-preview-server/issues/632)) ([4a5a3af](https://github.com/yschimke/compose-preview-server/commit/4a5a3af4d15c3adb5da835fb9331a5f261546a3d))
* **deps:** update compose-ai-tools to v2.4.0 ([#616](https://github.com/yschimke/compose-preview-server/issues/616)) ([6b23f6b](https://github.com/yschimke/compose-preview-server/commit/6b23f6b5cf19a8d34a2e8c905222040ce74969cb))
* **deps:** update dependency ee.schimke.composeai:rc-player-compose to v1.60.0 ([#617](https://github.com/yschimke/compose-preview-server/issues/617)) ([89fa9e9](https://github.com/yschimke/compose-preview-server/commit/89fa9e9fc6ee26298c486765d9e474870d99f008))
* **serve:** scope the process census, read cgroup v1, and sample it ([#618](https://github.com/yschimke/compose-preview-server/issues/618)) ([67bb5c1](https://github.com/yschimke/compose-preview-server/commit/67bb5c119fbd3f80f15175434cd3a5d779636b29))
* **ui-builder:** collapse legacy case-variant grants before authorizing ([#625](https://github.com/yschimke/compose-preview-server/issues/625)) ([77b6d51](https://github.com/yschimke/compose-preview-server/commit/77b6d5166c264290185fc4688019cc92cf195175))
* **ui-builder:** default the published-catalog path to none, m3-catalog is the one at risk ([#629](https://github.com/yschimke/compose-preview-server/issues/629)) ([43f7fa0](https://github.com/yschimke/compose-preview-server/commit/43f7fa056d702e32c33bb5d8efd6a9ca5eba75f2))
* **ui-builder:** keep the beside refusal to the row it belongs to ([#619](https://github.com/yschimke/compose-preview-server/issues/619)) ([bc27480](https://github.com/yschimke/compose-preview-server/commit/bc27480cc20c23dda82970d82a04652070a71eee))
* **ui-builder:** refuse what a widget brush cannot draw, and agree on the gradient axis ([#620](https://github.com/yschimke/compose-preview-server/issues/620)) ([5fd6bec](https://github.com/yschimke/compose-preview-server/commit/5fd6bec074d065852c600bf9238f3865662fab4e))
* **ui-builder:** take a design's own write action before changing its sidecars ([#606](https://github.com/yschimke/compose-preview-server/issues/606)) ([b288786](https://github.com/yschimke/compose-preview-server/commit/b28878621be29a3f4d208c6717b35642fe1d8146))
* **ui-builder:** undo the journal a refused commit wrote, and rename what it discards ([#611](https://github.com/yschimke/compose-preview-server/issues/611)) ([b1d73d2](https://github.com/yschimke/compose-preview-server/commit/b1d73d2d78d9937dc2097fce85f9a8f34f11531c))


### Performance Improvements

* **serve:** stop computing status-only progress counters on the front door ([#624](https://github.com/yschimke/compose-preview-server/issues/624)) ([53dd3cd](https://github.com/yschimke/compose-preview-server/commit/53dd3cd5065fcf801bfec5bf268fc8167879c738))

## [3.19.0](https://github.com/yschimke/compose-preview-server/compare/v3.18.0...v3.19.0) (2026-09-08)


### Features

* **serve:** one Full comparisons menu, and stage presentation in the panel ([#588](https://github.com/yschimke/compose-preview-server/issues/588)) ([d215bad](https://github.com/yschimke/compose-preview-server/commit/d215bad8195a498daa6eaa2626bfc2aca1922b56))
* **serve:** one renderer control, and the sibling as a peer of the kit ([#585](https://github.com/yschimke/compose-preview-server/issues/585)) ([a80ea5d](https://github.com/yschimke/compose-preview-server/commit/a80ea5d636e72378e6527cdd0b4450365403d804))
* **serve:** open the UI builder locally in one command ([#590](https://github.com/yschimke/compose-preview-server/issues/590)) ([ac96ca0](https://github.com/yschimke/compose-preview-server/commit/ac96ca0f4ebd09a08f8536700c3ba078b4baad9e))


### Bug Fixes

* **serve:** keep the renderer pill whole when live, and never join the sign-in ([#586](https://github.com/yschimke/compose-preview-server/issues/586)) ([c2a1ae6](https://github.com/yschimke/compose-preview-server/commit/c2a1ae62eb970d5c18f5c89a2041030c26b59734))
* **serve:** regenerate the goldens the compose-ai-tools 2.3.0 bump moved ([#582](https://github.com/yschimke/compose-preview-server/issues/582)) ([d790763](https://github.com/yschimke/compose-preview-server/commit/d790763ea8b713f2565e0db106c3fe60eb4b691a))
* **ui-builder:** match a github grant to its actor, and write the widget modifiers a design uses ([#589](https://github.com/yschimke/compose-preview-server/issues/589)) ([850e8a5](https://github.com/yschimke/compose-preview-server/commit/850e8a5103eb8b810cb770e5a6dc82ba4ecd1f70))

## [3.18.0](https://github.com/yschimke/compose-preview-server/compare/v3.17.0...v3.18.0) (2026-09-08)


### Features

* **serve:** split the design page's lane into Show and Diff against ([#574](https://github.com/yschimke/compose-preview-server/issues/574)) ([b43875f](https://github.com/yschimke/compose-preview-server/commit/b43875f916f7e60037b9ceee80b93a273e45c394))
* **serve:** surface the paired catalog on the front door and the viewer ([#576](https://github.com/yschimke/compose-preview-server/issues/576)) ([41d3e45](https://github.com/yschimke/compose-preview-server/commit/41d3e45345e8a1fc845d8f077067b6ee787b1918))


### Bug Fixes

* clear every Kotlin compile warning in the build ([#569](https://github.com/yschimke/compose-preview-server/issues/569)) ([b2dad78](https://github.com/yschimke/compose-preview-server/commit/b2dad78198a999c5c9d8c99bbef1164e298ffb1e))
* **serve:** never let a UI-builder persistence failure abort startup ([#577](https://github.com/yschimke/compose-preview-server/issues/577)) ([5dfd7a1](https://github.com/yschimke/compose-preview-server/commit/5dfd7a17f4855a02dd83bcf9a2a1bf3a31952dd4))
* **serve:** one "Compare to" row, and gate both paired links on what resolves ([#579](https://github.com/yschimke/compose-preview-server/issues/579)) ([a94c9fb](https://github.com/yschimke/compose-preview-server/commit/a94c9fbe000d9e5265280b27ec2ea3ed884d6aa0))
* **ui-builder:** bound retained revisions by bytes and report state headroom ([#573](https://github.com/yschimke/compose-preview-server/issues/573)) ([05a0047](https://github.com/yschimke/compose-preview-server/commit/05a0047c969394ea6ed3bfc75b1e7de06eba2526))
* **ui-builder:** bound undo state by bytes and raise the state ceiling ([#575](https://github.com/yschimke/compose-preview-server/issues/575)) ([391016c](https://github.com/yschimke/compose-preview-server/commit/391016c6695c2b26cf8f2657277ddff4f0147551))

## [3.17.0](https://github.com/yschimke/compose-preview-server/compare/v3.16.0...v3.17.0) (2026-09-07)


### Features

* **design:** compile and render a design locally with --local ([#561](https://github.com/yschimke/compose-preview-server/issues/561)) ([65446a7](https://github.com/yschimke/compose-preview-server/commit/65446a7ace46b36d3b57d07bb2f3d0294abc26fe))
* **serve:** compare every variant of a component under its own render ([#558](https://github.com/yschimke/compose-preview-server/issues/558)) ([de5c2d5](https://github.com/yschimke/compose-preview-server/commit/de5c2d50bf435d597044fd4f0f53dd39e2c0cb39))
* **serve:** one vocabulary for comparing, and a parity page that opens components ([#553](https://github.com/yschimke/compose-preview-server/issues/553)) ([09d265f](https://github.com/yschimke/compose-preview-server/commit/09d265f1514652b0b2e28e901bc170249cc2f1a2))
* **serve:** open the approval page with the requested capability ticked ([#559](https://github.com/yschimke/compose-preview-server/issues/559)) ([4290e25](https://github.com/yschimke/compose-preview-server/commit/4290e25ad8a732939e335cf06dcb8382d598e404))


### Bug Fixes

* **deps:** update compose-ai-tools ([#565](https://github.com/yschimke/compose-preview-server/issues/565)) ([ee806a7](https://github.com/yschimke/compose-preview-server/commit/ee806a7ed180b221344a6384dfbc96a7b8bd94cf))
* **deps:** update dependency io.github.classgraph:classgraph to v4.8.195 ([#566](https://github.com/yschimke/compose-preview-server/issues/566)) ([64137de](https://github.com/yschimke/compose-preview-server/commit/64137de599724a544cec99fccc653911058600b0))
* **playground:** let the first-frame render budget follow renderTimeoutSeconds ([#552](https://github.com/yschimke/compose-preview-server/issues/552)) ([ae7ee69](https://github.com/yschimke/compose-preview-server/commit/ae7ee69ad3bf5e5c9b1b4b6f8afcbf9d3d7830be))
* **serve:** say the capture has to be pasted when this host cannot embed it ([#562](https://github.com/yschimke/compose-preview-server/issues/562)) ([e5acbe6](https://github.com/yschimke/compose-preview-server/commit/e5acbe6e8342c218b9b513c5f114edaeaa3da667))
* **test:** follow the pages chip's rename to "N design pages" ([#560](https://github.com/yschimke/compose-preview-server/issues/560)) ([c8f1b6a](https://github.com/yschimke/compose-preview-server/commit/c8f1b6a27a2c538d3ee6f156ae5f47abc322fea4))


### Performance Improvements

* **serve:** write every preview id once, in one alias table ([#564](https://github.com/yschimke/compose-preview-server/issues/564)) ([6f5dcd7](https://github.com/yschimke/compose-preview-server/commit/6f5dcd76358b61754e3e7d1a1251d5b7c5025f2d))

## [3.16.0](https://github.com/yschimke/compose-preview-server/compare/v3.15.0...v3.16.0) (2026-09-07)


### Bug Fixes

* **playground:** put android.jar on the compile classpath for an android bundle ([#544](https://github.com/yschimke/compose-preview-server/issues/544)) ([59a52a1](https://github.com/yschimke/compose-preview-server/commit/59a52a1b4e9bd4ef44eb11553d1b49265caaa92c))

## [3.15.0](https://github.com/yschimke/compose-preview-server/compare/v3.14.0...v3.15.0) (2026-09-07)


### Bug Fixes

* **ui-builder:** handle the BUNDLE export format the contracts bump added ([#542](https://github.com/yschimke/compose-preview-server/issues/542)) ([d1c4637](https://github.com/yschimke/compose-preview-server/commit/d1c46373eedca77b928a840e3ca52c1b35fc604a))

## [3.14.0](https://github.com/yschimke/compose-preview-server/compare/v3.13.0...v3.14.0) (2026-09-07)


### Features

* **ui-builder:** a design command, so getting pixels or source out is not a bespoke script ([#532](https://github.com/yschimke/compose-preview-server/issues/532)) ([08649a4](https://github.com/yschimke/compose-preview-server/commit/08649a40c97c4cca75251867d9765147a5b4e04a))
* **ui-builder:** export a widget as a bundle, its pictures beside its source ([#533](https://github.com/yschimke/compose-preview-server/issues/533)) ([67ff67f](https://github.com/yschimke/compose-preview-server/commit/67ff67ffc5654f63cb5d34132f11d8028fa290e1))
* **ui-builder:** render a Wear widget on the native preview lane ([#535](https://github.com/yschimke/compose-preview-server/issues/535)) ([a6723d0](https://github.com/yschimke/compose-preview-server/commit/a6723d0946e9e6b3644766b4f77e119a00651bb9))
* **ui-builder:** say what undo would take back before you press it ([#538](https://github.com/yschimke/compose-preview-server/issues/538)) ([02e8647](https://github.com/yschimke/compose-preview-server/commit/02e86473c400435e1839261f0ba7f5be611c0d1c))


### Bug Fixes

* **deps:** update compose-ai-tools ([#540](https://github.com/yschimke/compose-preview-server/issues/540)) ([b84237a](https://github.com/yschimke/compose-preview-server/commit/b84237a182150f5525c8ee9fab7c2349f58e84da))
* **deps:** update compose-preview-contracts to v2.11.0 ([#541](https://github.com/yschimke/compose-preview-server/issues/541)) ([2c7740b](https://github.com/yschimke/compose-preview-server/commit/2c7740b08b7f496dbb785161e27068ddce1d6fad))
* **deps:** update rc-player-compose to 1.59.3 ([#539](https://github.com/yschimke/compose-preview-server/issues/539)) ([af4ba73](https://github.com/yschimke/compose-preview-server/commit/af4ba736a8d10aefc058016bf72c9a6cbbd840ba))

## [3.13.0](https://github.com/yschimke/compose-preview-server/compare/v3.12.0...v3.13.0) (2026-09-07)


### Features

* **ui-builder:** inline a widget background picture, so a design with artwork exports ([#524](https://github.com/yschimke/compose-preview-server/issues/524)) ([02cec24](https://github.com/yschimke/compose-preview-server/commit/02cec245d98b719839983487995b6ff7e832ccbd))


### Bug Fixes

* **deps:** update dependency dev.snipme:highlights to v1.1.0 ([#500](https://github.com/yschimke/compose-preview-server/issues/500)) ([6927a16](https://github.com/yschimke/compose-preview-server/commit/6927a16fa34c2557239a14343990df009c13973b))
* **deps:** update dependency ee.schimke.composeai:rc-player-compose to v1.59.1 ([#519](https://github.com/yschimke/compose-preview-server/issues/519)) ([7595106](https://github.com/yschimke/compose-preview-server/commit/7595106cb732aa7e430d187df9e29a98130a0965))
* **ui-builder:** emit a six-digit colour opaque, so a generated widget is not invisible ([#517](https://github.com/yschimke/compose-preview-server/issues/517)) ([be585c4](https://github.com/yschimke/compose-preview-server/commit/be585c4e394c013e3a8315649ec0242626f7c8ad))
* **ui-builder:** give a generated row the alignment the canvas gives it ([#525](https://github.com/yschimke/compose-preview-server/issues/525)) ([07d17d5](https://github.com/yschimke/compose-preview-server/commit/07d17d50fce9c1d28f249cdad78703740b2d4bbc))
* **ui-builder:** lay the canvas frame out in the design's pixels, not the browser's ([#531](https://github.com/yschimke/compose-preview-server/issues/531)) ([6eda4a6](https://github.com/yschimke/compose-preview-server/commit/6eda4a6370c10214439627ebe9edd334371e4a29))
* **ui-builder:** say why a widget has no native preview, not that it has no @Preview ([#526](https://github.com/yschimke/compose-preview-server/issues/526)) ([354ad78](https://github.com/yschimke/compose-preview-server/commit/354ad780709078cd584aac6132b88c4f8d561c16))

## [3.12.0](https://github.com/yschimke/compose-preview-server/compare/v3.11.0...v3.12.0) (2026-09-06)


### Features

* **ui-builder:** a RemoveNodeProperty operation, sent as the null write the server unsets on ([#505](https://github.com/yschimke/compose-preview-server/issues/505)) ([8aef08a](https://github.com/yschimke/compose-preview-server/commit/8aef08a178591a3399989d5f5cd4a70c9bd06574))
* **ui-builder:** carry unacknowledged comments on tool replies, and separate seen from settled ([#512](https://github.com/yschimke/compose-preview-server/issues/512)) ([2948685](https://github.com/yschimke/compose-preview-server/commit/2948685599370b109644c38ed0fb50ddcc84eaec))
* **ui-builder:** read RemoveNodePropertyMutationV1, the unset in its own words ([#513](https://github.com/yschimke/compose-preview-server/issues/513)) ([96e6a45](https://github.com/yschimke/compose-preview-server/commit/96e6a45878c8fd036fde8b599abaef5ef1283591))


### Bug Fixes

* **ui-builder:** carry the asset registry across the language boundary, and rehash the fixtures ([#514](https://github.com/yschimke/compose-preview-server/issues/514)) ([84e0758](https://github.com/yschimke/compose-preview-server/commit/84e075813ab5f93c2f039533dbbb2489f6271ae6))
* **ui-builder:** compose a card's content in a Box in the record-driven export, as the canvas draws it ([#506](https://github.com/yschimke/compose-preview-server/issues/506)) ([68b1cfd](https://github.com/yschimke/compose-preview-server/commit/68b1cfdb8416ec3cfb33f4bbdfb366b17597d007))
* **ui-builder:** write the widget vocabulary remote-m3 offers, and redirect the catalog-less design URL ([#515](https://github.com/yschimke/compose-preview-server/issues/515)) ([9cb8d0b](https://github.com/yschimke/compose-preview-server/commit/9cb8d0bcca8879dd8575313781997126f29b04dd))

## [3.11.0](https://github.com/yschimke/compose-preview-server/compare/v3.10.0...v3.11.0) (2026-09-06)


### Features

* **ui-builder:** a tool surface an agent can work in — context, correction, cleanup ([#495](https://github.com/yschimke/compose-preview-server/issues/495)) ([61993d1](https://github.com/yschimke/compose-preview-server/commit/61993d16fa4691a122d33cc3edd7be603fa4ecc9))
* **ui-builder:** export a screen on the devices its design named ([#498](https://github.com/yschimke/compose-preview-server/issues/498)) ([c59d7d0](https://github.com/yschimke/compose-preview-server/commit/c59d7d009a0c93e55d40d7859ae7cb671d74ac67))
* **ui-builder:** generate the custom-component operation for an inline body ([#471](https://github.com/yschimke/compose-preview-server/issues/471)) ([e0ce003](https://github.com/yschimke/compose-preview-server/commit/e0ce003581fa251577377e76306ce7393282b0f7))
* **ui-builder:** make an ordinary screen export ([#494](https://github.com/yschimke/compose-preview-server/issues/494)) ([6fe1c2a](https://github.com/yschimke/compose-preview-server/commit/6fe1c2a4756553c4e212f6234f1d178735b863e9))
* **ui-builder:** mark the palette rows the Compose export cannot write ([#502](https://github.com/yschimke/compose-preview-server/issues/502)) ([ef5bbc8](https://github.com/yschimke/compose-preview-server/commit/ef5bbc84432c720d6c351eee914cf7c87a78630d))
* **ui-builder:** play inline Remote Compose content by capturing it ([#504](https://github.com/yschimke/compose-preview-server/issues/504)) ([33f69a0](https://github.com/yschimke/compose-preview-server/commit/33f69a08795e6a5ef96176e1e25548cfa99aca79))
* **ui-builder:** put a picture in a design, end to end ([#503](https://github.com/yschimke/compose-preview-server/issues/503)) ([af58f10](https://github.com/yschimke/compose-preview-server/commit/af58f10ec3a01b684d47d08157b3eb76c85e4037))


### Bug Fixes

* **deps:** update dependency ee.schimke.composeai:rc-player-compose to v1.59.0 ([#501](https://github.com/yschimke/compose-preview-server/issues/501)) ([2c91a9e](https://github.com/yschimke/compose-preview-server/commit/2c91a9e90e5721a42f0ca202349c458b2aaf2fc0))
* **serve:** carry the density a preview actually renders at ([#472](https://github.com/yschimke/compose-preview-server/issues/472)) ([3192698](https://github.com/yschimke/compose-preview-server/commit/319269809952436f9e212a0fbb345a7a142c52cf))
* **serve:** resolve the RC replay's density from the device too ([#482](https://github.com/yschimke/compose-preview-server/issues/482)) ([e666965](https://github.com/yschimke/compose-preview-server/commit/e666965b652a64a976c7d12fabffaabe85a8e870))
* **ui-builder:** refuse at commit what fails at render or export ([#497](https://github.com/yschimke/compose-preview-server/issues/497)) ([d75bff6](https://github.com/yschimke/compose-preview-server/commit/d75bff68579e0979a6288d851797aef1f1d1c9df))
* **ui-builder:** wrap a card with no height, and name a coloured root that does not fill the frame ([#499](https://github.com/yschimke/compose-preview-server/issues/499)) ([69d8d12](https://github.com/yschimke/compose-preview-server/commit/69d8d126a08bfcdfdcf11b57a42a346e9c82bbbd))

## [3.10.0](https://github.com/yschimke/compose-preview-server/compare/v3.9.0...v3.10.0) (2026-09-06)


### Features

* **serve:** offer the UI builder from the front door, and collapse its search into the bar ([#459](https://github.com/yschimke/compose-preview-server/issues/459)) ([33bc400](https://github.com/yschimke/compose-preview-server/commit/33bc400239ca3884ac138a4606fb9313e4924d75))
* **serve:** stage a render's own ground into the PNG with ?bg= ([#467](https://github.com/yschimke/compose-preview-server/issues/467)) ([96514cc](https://github.com/yschimke/compose-preview-server/commit/96514cc09af5c524ac28bde5c7e82327ac688e32))
* **ui-builder:** add a Lottie element to the Wear widget catalog ([#457](https://github.com/yschimke/compose-preview-server/issues/457)) ([b1a4951](https://github.com/yschimke/compose-preview-server/commit/b1a49515c26e65a1380d229219d1986d1b1f8db5))
* **ui-builder:** an agent's grant is a delegation, and a design can be shared ([#468](https://github.com/yschimke/compose-preview-server/issues/468)) ([56949a0](https://github.com/yschimke/compose-preview-server/commit/56949a05a488a565fff885230c423928775dea3b))
* **ui-builder:** edit a screen at its extent, beside the frame it ships at ([#458](https://github.com/yschimke/compose-preview-server/issues/458)) ([ef4e2e6](https://github.com/yschimke/compose-preview-server/commit/ef4e2e6da827d1ae8db6cacc38d12900c048e8b3))
* **ui-builder:** embed Remote Compose in mobile and Wear designs, and Compose back inside it ([#460](https://github.com/yschimke/compose-preview-server/issues/460)) ([58a27fd](https://github.com/yschimke/compose-preview-server/commit/58a27fd211df0b1869788b57c24194ebd0bfff03))
* **ui-builder:** let a design name the devices it exports as ([#465](https://github.com/yschimke/compose-preview-server/issues/465)) ([08e6aae](https://github.com/yschimke/compose-preview-server/commit/08e6aae8afd881b5777da5f54e4933ed8f042098))


### Bug Fixes

* **build:** check every published module's POM, not only the server's ([#454](https://github.com/yschimke/compose-preview-server/issues/454)) ([eb711f7](https://github.com/yschimke/compose-preview-server/commit/eb711f73a1944f1e34fd039afb524051274d057e))
* **serve:** fill a triptych column with the frame it is showing ([#470](https://github.com/yschimke/compose-preview-server/issues/470)) ([f2adbee](https://github.com/yschimke/compose-preview-server/commit/f2adbeea11afdf5c295bb8bc6c49f3500c1821f7))
* **serve:** keep the eyedropper's readout out of the spec lane's width ([#469](https://github.com/yschimke/compose-preview-server/issues/469)) ([1e763cb](https://github.com/yschimke/compose-preview-server/commit/1e763cba8a3e2456e5ebdf44c2016f375c6776a3))
* **viewer:** freeze the eyedropper reading that is on screen ([#466](https://github.com/yschimke/compose-preview-server/issues/466)) ([3393c75](https://github.com/yschimke/compose-preview-server/commit/3393c75e25a4d377ad729e16e2d782d08d3af3bd))

## [3.9.0](https://github.com/yschimke/compose-preview-server/compare/v3.8.0...v3.9.0) (2026-09-06)


### Features

* **serve:** let an MCP agent present a grant it obtained mid-session ([#445](https://github.com/yschimke/compose-preview-server/issues/445)) ([46f91b6](https://github.com/yschimke/compose-preview-server/commit/46f91b6972e5ec03a383b53555fe5a044a724935))
* **ui-builder:** design the component-packs screens, and follow the chrome that moved ([#438](https://github.com/yschimke/compose-preview-server/issues/438)) ([f6e0009](https://github.com/yschimke/compose-preview-server/commit/f6e00093b15adb2873d95f7f85293c4c285f6f79))
* **ui-builder:** let an operator repair a quarantined design, not only delete it ([#448](https://github.com/yschimke/compose-preview-server/issues/448)) ([a95414d](https://github.com/yschimke/compose-preview-server/commit/a95414dc332b4ed6dbe2010141bbbfa8f936864f))
* **ui-builder:** open a new Material 3 screen on a phone, not the fixture's canvas ([#447](https://github.com/yschimke/compose-preview-server/issues/447)) ([87a7c6e](https://github.com/yschimke/compose-preview-server/commit/87a7c6e22ed92b07e3738452303bf88f6feaf972))
* **ui-builder:** write a Wear pack component from its record ([#444](https://github.com/yschimke/compose-preview-server/issues/444)) ([f174bae](https://github.com/yschimke/compose-preview-server/commit/f174bae4718c1fed8179513f3a2fccc0f4456fa2))


### Bug Fixes

* **release:** derive the Maven publish set, and split the release lanes ([#449](https://github.com/yschimke/compose-preview-server/issues/449)) ([0541a93](https://github.com/yschimke/compose-preview-server/commit/0541a9327e4e240572490d286065a9df7da48a9a))
* **ui-builder-runtime:** name the designs a host cannot serve, not just how many ([#440](https://github.com/yschimke/compose-preview-server/issues/440)) ([2b82b88](https://github.com/yschimke/compose-preview-server/commit/2b82b885882745be521d6059b3bb8bd2983f11ca))
* **ui-builder-runtime:** trim a repair candidate's slot, not just its node map ([#452](https://github.com/yschimke/compose-preview-server/issues/452)) ([3572e70](https://github.com/yschimke/compose-preview-server/commit/3572e7083ad9e5555800da6e468ba8b7f9420a7c))
* **ui-builder:** bound a design's roots, and give the widget background a brush to hold ([#450](https://github.com/yschimke/compose-preview-server/issues/450)) ([e7533aa](https://github.com/yschimke/compose-preview-server/commit/e7533aa7dd7f65acaa343ec88c287730a2317d04))
* **ui-builder:** check a stored design when it is used, not when the service starts ([#439](https://github.com/yschimke/compose-preview-server/issues/439)) ([dbcb6e9](https://github.com/yschimke/compose-preview-server/commit/dbcb6e924731988a861053cb2a9481e129a9aa4f))
* **ui-builder:** generate a widget preview that renders at the widget's footprint ([#446](https://github.com/yschimke/compose-preview-server/issues/446)) ([31ed230](https://github.com/yschimke/compose-preview-server/commit/31ed23074e66cefd218447b436b2fdba8ff3898a))

## [3.8.0](https://github.com/yschimke/compose-preview-server/compare/v3.7.0...v3.8.0) (2026-09-06)


### Features

* **serve:** connect without a grant on a public box, and refresh within a session ([#434](https://github.com/yschimke/compose-preview-server/issues/434)) ([4b64d8d](https://github.com/yschimke/compose-preview-server/commit/4b64d8df1e4a678b2dea19c2203ff7005d9923a1))
* **ui-builder:** export the determinate progress indicator ([#435](https://github.com/yschimke/compose-preview-server/issues/435)) ([8068358](https://github.com/yschimke/compose-preview-server/commit/80683581e7d8c904ff47b21cc73b5640e23bc61e))
* **ui-builder:** keep designs in the repository, and design the builder's screens with the builder ([#433](https://github.com/yschimke/compose-preview-server/issues/433)) ([6a268d5](https://github.com/yschimke/compose-preview-server/commit/6a268d57ccc659f505984dccdff71a5c42ca52bd))
* **ui-builder:** offer other catalogs' components as platform-scoped packs ([#421](https://github.com/yschimke/compose-preview-server/issues/421)) ([3149e18](https://github.com/yschimke/compose-preview-server/commit/3149e182fdebe7631f11f6881db9eab618774a98))
* **ui-builder:** read a component pack's record from the served catalog ([#437](https://github.com/yschimke/compose-preview-server/issues/437)) ([57bcdfb](https://github.com/yschimke/compose-preview-server/commit/57bcdfb4449abe2a94c0d4e7f587a7f4c5dd8f44))

## [3.7.0](https://github.com/yschimke/compose-preview-server/compare/v3.6.0...v3.7.0) (2026-09-06)


### Features

* admin screen to manage UI-builder designs, and a friendlier New design dialog ([#423](https://github.com/yschimke/compose-preview-server/issues/423)) ([27cd6f4](https://github.com/yschimke/compose-preview-server/commit/27cd6f49f4787c1071dfaba4814f4a744236e344))
* **serve:** collapse the filed-issue panel on the viewer and parity pages ([#427](https://github.com/yschimke/compose-preview-server/issues/427)) ([85741ca](https://github.com/yschimke/compose-preview-server/commit/85741ca1d1191ca0db209ebd3652aa17baf04471))
* **ui-builder:** export to Figma from the toolbar, with live SVG and PNG links ([#425](https://github.com/yschimke/compose-preview-server/issues/425)) ([39072e4](https://github.com/yschimke/compose-preview-server/commit/39072e4f22f268805957de85399e7cad0ba2bf5e))


### Bug Fixes

* **serve:** stop the OAuth client cap from becoming a lifetime quota ([#422](https://github.com/yschimke/compose-preview-server/issues/422)) ([0fac5b2](https://github.com/yschimke/compose-preview-server/commit/0fac5b2abc99c2da5e28fd3cdae6102b125af4e9))
* **ui-builder:** require a slot's role and trait both, and widen the free slots to match ([#424](https://github.com/yschimke/compose-preview-server/issues/424)) ([b72e5b2](https://github.com/yschimke/compose-preview-server/commit/b72e5b295ccbe450543db242083a36b40df2bda5))

## [3.6.0](https://github.com/yschimke/compose-preview-server/compare/v3.5.0...v3.6.0) (2026-09-06)


### Features

* **serve:** collapse the compare wall's Bugs column to one line ([#420](https://github.com/yschimke/compose-preview-server/issues/420)) ([e027039](https://github.com/yschimke/compose-preview-server/commit/e02703906f68d5c2445beeefb7245a7422a82e1a))
* **ui-builder:** export a button's container colour, whichever style it is ([#417](https://github.com/yschimke/compose-preview-server/issues/417)) ([1c8f66e](https://github.com/yschimke/compose-preview-server/commit/1c8f66e37c70effe191b31cde91196abc9ba1776))


### Bug Fixes

* **serve:** ignore registration metadata the OAuth façade has no use for ([#419](https://github.com/yschimke/compose-preview-server/issues/419)) ([c3367ef](https://github.com/yschimke/compose-preview-server/commit/c3367ef5d549626a5b9272e379ba50404e5484ad))

## [3.5.0](https://github.com/yschimke/compose-preview-server/compare/v3.4.0...v3.5.0) (2026-09-06)


### Features

* **serve:** let an MCP client discover and complete authorization on its own ([#413](https://github.com/yschimke/compose-preview-server/issues/413)) ([598fe0c](https://github.com/yschimke/compose-preview-server/commit/598fe0cd178fbf53ab8a6b6c06d5eda75a1f9c6d))
* **ui-builder:** draw each palette row as the component it inserts ([#410](https://github.com/yschimke/compose-preview-server/issues/410)) ([0840796](https://github.com/yschimke/compose-preview-server/commit/08407967025891be8c543ac520f31c1639689788))
* **ui-builder:** export a lazy list, row and grid instead of refusing them ([#414](https://github.com/yschimke/compose-preview-server/issues/414)) ([be5c84c](https://github.com/yschimke/compose-preview-server/commit/be5c84c99984cc66cf4924b3f0846a74b02a7123))
* **ui-builder:** export a text field and a progress indicator ([#399](https://github.com/yschimke/compose-preview-server/issues/399)) ([3a118f0](https://github.com/yschimke/compose-preview-server/commit/3a118f0c399695ee5018f2437d2343a643928c6f))
* **ui-builder:** express every authored modifier, or refuse it by name ([#403](https://github.com/yschimke/compose-preview-server/issues/403)) ([2ea7430](https://github.com/yschimke/compose-preview-server/commit/2ea743070a9a08407969812601d4c4989c78cbc6))
* **ui-builder:** group the component menu by catalog family and offer variants ([#405](https://github.com/yschimke/compose-preview-server/issues/405)) ([328afd8](https://github.com/yschimke/compose-preview-server/commit/328afd81ff63e8912d68d219b93493604b22409b))
* **ui-builder:** render Wear designs on Android, and complete the Wear catalog ([#407](https://github.com/yschimke/compose-preview-server/issues/407)) ([bca67af](https://github.com/yschimke/compose-preview-server/commit/bca67afe4719d71afa36b785f68da9700b4ea0b9))


### Bug Fixes

* **serve:** scope a catalog's issue badges to its own design system ([#416](https://github.com/yschimke/compose-preview-server/issues/416)) ([89bfe97](https://github.com/yschimke/compose-preview-server/commit/89bfe97abf78eb7a465ba5f68bef471cf80347af))
* **ui-builder-runtime:** checksum the persistence payload as stored ([#411](https://github.com/yschimke/compose-preview-server/issues/411)) ([15ae9dd](https://github.com/yschimke/compose-preview-server/commit/15ae9ddab4a3f67951447e6a3f716854d9a98630))
* **ui-builder:** let the Confetti design validate and export again ([#401](https://github.com/yschimke/compose-preview-server/issues/401)) ([9009220](https://github.com/yschimke/compose-preview-server/commit/9009220664c59d5aa4145a0f9f88ec82e213ac36))
* **ui-builder:** say what is actually wrong with the two variant properties left ([#408](https://github.com/yschimke/compose-preview-server/issues/408)) ([e5e8a9a](https://github.com/yschimke/compose-preview-server/commit/e5e8a9ad0fae456aeb7afe8df41242177aca425d))
* **ui-builder:** stop a burst of edits from dropping most of itself ([#409](https://github.com/yschimke/compose-preview-server/issues/409)) ([dee9a16](https://github.com/yschimke/compose-preview-server/commit/dee9a16b88a23411338a48c0c832ba085816809b))

## [3.4.0](https://github.com/yschimke/compose-preview-server/compare/v3.3.0...v3.4.0) (2026-09-05)


### ⚠ BREAKING CHANGES

* **ui-builder:** borrow only foundation into the wear catalog ([#389](https://github.com/yschimke/compose-preview-server/issues/389))

### Features

* **deploy:** serve the Wear M3 authoring adapter by default ([#373](https://github.com/yschimke/compose-preview-server/issues/373)) ([47833a0](https://github.com/yschimke/compose-preview-server/commit/47833a004472f988a272df2e0652117fa76787d8))
* **dist:** state the distribution's Java floor for a launcher to preflight ([#369](https://github.com/yschimke/compose-preview-server/issues/369)) ([193768b](https://github.com/yschimke/compose-preview-server/commit/193768b8b4f15ca0808fbaed5a62c17c75514a7a))
* **ui-builder-runtime:** apply a modifier chain the browser writes ([#382](https://github.com/yschimke/compose-preview-server/issues/382)) ([d0e068b](https://github.com/yschimke/compose-preview-server/commit/d0e068b5aa214e5704cda30bf9411075947e91d2))
* **ui-builder:** add a dialog and date and time pickers to the catalog ([#375](https://github.com/yschimke/compose-preview-server/issues/375)) ([c9600cf](https://github.com/yschimke/compose-preview-server/commit/c9600cf6e24739aafe7482d75cb4ba01225f8873))
* **ui-builder:** add a slider and a progress indicator to the catalog ([#386](https://github.com/yschimke/compose-preview-server/issues/386)) ([1f20131](https://github.com/yschimke/compose-preview-server/commit/1f20131b8e72565e907cf89797f814a2486ec1e2))
* **ui-builder:** add a text field and a radio button to the catalog ([#384](https://github.com/yschimke/compose-preview-server/issues/384)) ([1f5acf2](https://github.com/yschimke/compose-preview-server/commit/1f5acf2abd001f513d52c9a682f0eef965e162c1))
* **ui-builder:** add checkbox and switch to the catalog ([#383](https://github.com/yschimke/compose-preview-server/issues/383)) ([98e1217](https://github.com/yschimke/compose-preview-server/commit/98e1217dbc8627c8221403399d7d8863e9112da5))
* **ui-builder:** advertise five components the catalog already renders ([#380](https://github.com/yschimke/compose-preview-server/issues/380)) ([181763d](https://github.com/yschimke/compose-preview-server/commit/181763dbac63a19d9cd3fe82905f0ee5a2083ffc))
* **ui-builder:** author a Wear screen, and prove what it generates ([#360](https://github.com/yschimke/compose-preview-server/issues/360)) ([5b339a3](https://github.com/yschimke/compose-preview-server/commit/5b339a31a80d54e7da12628179b0dd62f3837a9b))
* **ui-builder:** author align and weight as modifiers, not properties ([#396](https://github.com/yschimke/compose-preview-server/issues/396)) ([6b4d105](https://github.com/yschimke/compose-preview-server/commit/6b4d10571e22a03a6caa67b145490ea35e048adf))
* **ui-builder:** export a layout weight, and matchParentSize in a box ([#385](https://github.com/yschimke/compose-preview-server/issues/385)) ([49913a0](https://github.com/yschimke/compose-preview-server/commit/49913a0b165eb95b4584b4186d0fcaf55fbbc9ef))
* **ui-builder:** export Remote Compose source for remote-m3 designs ([#364](https://github.com/yschimke/compose-preview-server/issues/364)) ([52275cd](https://github.com/yschimke/compose-preview-server/commit/52275cdfd0db52869bf372fa67f8b5eb05fee108))
* **ui-builder:** frame the design, zoom it, and cut the inspector down to the code ([#372](https://github.com/yschimke/compose-preview-server/issues/372)) ([2494f02](https://github.com/yschimke/compose-preview-server/commit/2494f02547841fe6a0ef044715d808a585f683c1))
* **ui-builder:** implement the state variable and event binding mutations ([#398](https://github.com/yschimke/compose-preview-server/issues/398)) ([fca7217](https://github.com/yschimke/compose-preview-server/commit/fca7217448801d910f349f2945b4b193026a952b))
* **ui-builder:** let a button's style and an icon button's variant select components ([#392](https://github.com/yschimke/compose-preview-server/issues/392)) ([35fa2e6](https://github.com/yschimke/compose-preview-server/commit/35fa2e6e5599c5f292a514f5de3bbb1c78daceec))
* **ui-builder:** let a card's variant select the component it names ([#388](https://github.com/yschimke/compose-preview-server/issues/388)) ([a2c395c](https://github.com/yschimke/compose-preview-server/commit/a2c395ca4def3a2c3d1e616ac88677f82d462407))
* **ui-builder:** let a client write a node's modifier chain, and lay a node out from its menu ([#378](https://github.com/yschimke/compose-preview-server/issues/378)) ([5ec4d2d](https://github.com/yschimke/compose-preview-server/commit/5ec4d2da96d4fc602caa2cd5aefd76f00fcb3f41))
* **ui-builder:** let an agent wait for a design to change, rather than ask again ([#356](https://github.com/yschimke/compose-preview-server/issues/356)) ([1c595f7](https://github.com/yschimke/compose-preview-server/commit/1c595f7b7600fb9e6d935dc0bf9f9371b94f49a9))
* **ui-builder:** let the chrome's text be selected and copied ([#367](https://github.com/yschimke/compose-preview-server/issues/367)) ([8d81c06](https://github.com/yschimke/compose-preview-server/commit/8d81c0610759bbbb4a1316dac88cb8779b1e281a))
* **ui-builder:** render the modifier vocabulary, and edit a node where it is drawn ([#390](https://github.com/yschimke/compose-preview-server/issues/390)) ([e34c47e](https://github.com/yschimke/compose-preview-server/commit/e34c47e640dd63b09f59b2ecad9c266c1629a54c))
* **ui-builder:** seed inserted containers with typical default content ([#368](https://github.com/yschimke/compose-preview-server/issues/368)) ([0763b39](https://github.com/yschimke/compose-preview-server/commit/0763b3978b2480152b760fee01f161aba3a82830))
* **ui-builder:** set a theme typeface on a design, resolved by the host ([#381](https://github.com/yschimke/compose-preview-server/issues/381)) ([ff0401e](https://github.com/yschimke/compose-preview-server/commit/ff0401e4935ff397a83059f2ea1b7e32957a5779))
* **viewer:** show each history version as a thumbnail ([#359](https://github.com/yschimke/compose-preview-server/issues/359)) ([3200bea](https://github.com/yschimke/compose-preview-server/commit/3200beac6d87f7c4bb21609ee2c20c81d6e74b85))


### Bug Fixes

* **rc-fonts:** vendor Inter, so the four conference theme specimens render ([#387](https://github.com/yschimke/compose-preview-server/issues/387)) ([517653b](https://github.com/yschimke/compose-preview-server/commit/517653b37edc5ab2df347569e2d0fec7fdb0516a))
* **ui-builder:** answer a zero-second design wait from the catch-up, not the clock ([#362](https://github.com/yschimke/compose-preview-server/issues/362)) ([36445ae](https://github.com/yschimke/compose-preview-server/commit/36445aee3b544be9ecc4b76a97651eb7bc5c3ee6))
* **ui-builder:** export icons, card containers and one canonical enum wrapper ([#363](https://github.com/yschimke/compose-preview-server/issues/363)) ([255cf80](https://github.com/yschimke/compose-preview-server/commit/255cf80129ef1bf67eb6ff498f9e39530db8e51d))
* **ui-builder:** send the page's token with every request, and build catalog paths that interpolate ([#377](https://github.com/yschimke/compose-preview-server/issues/377)) ([b6e6d6b](https://github.com/yschimke/compose-preview-server/commit/b6e6d6b908abaed1fbbe0123e673d6ec509abf45))


### Code Refactoring

* **ui-builder:** borrow only foundation into the wear catalog ([#389](https://github.com/yschimke/compose-preview-server/issues/389)) ([58158af](https://github.com/yschimke/compose-preview-server/commit/58158af688531a5648a971d818aee774f9c784f3))

## [3.3.0](https://github.com/yschimke/compose-preview-server/compare/v3.2.0...v3.3.0) (2026-09-05)


### Features

* **ui-builder:** author every WearWidgetBrush background on the widget container ([#328](https://github.com/yschimke/compose-preview-server/issues/328)) ([d7f4b7b](https://github.com/yschimke/compose-preview-server/commit/d7f4b7b15b4f5948c4666f3f02a6ae93a71f90b4))
* **ui-builder:** author Wear screens with a stadium ScreenScaffold stand-in ([#354](https://github.com/yschimke/compose-preview-server/issues/354)) ([38e2db6](https://github.com/yschimke/compose-preview-server/commit/38e2db6348cf7e6d16fe52bbe8c6a6822a2f2f86))
* **ui-builder:** canvas-forward editor chrome on collapsible docks ([#340](https://github.com/yschimke/compose-preview-server/issues/340)) ([149a8c8](https://github.com/yschimke/compose-preview-server/commit/149a8c8904834c13efb847df73e955e5c00462c7))
* **ui-builder:** capture a component onto the reference, and build it back ([#322](https://github.com/yschimke/compose-preview-server/issues/322)) ([66c3c88](https://github.com/yschimke/compose-preview-server/commit/66c3c88fbbea73805405f504953760a5a426279b))
* **ui-builder:** create a design with POST or PUT, never a GET ([#342](https://github.com/yschimke/compose-preview-server/issues/342)) ([bec4952](https://github.com/yschimke/compose-preview-server/commit/bec49528827dde989b8046713bcbe0a51252e010))
* **ui-builder:** discuss a design where it is built, and watch the discussion ([#351](https://github.com/yschimke/compose-preview-server/issues/351)) ([04ccf86](https://github.com/yschimke/compose-preview-server/commit/04ccf8648bbc863188f4fedd1f782d228a4c8cf8))
* **ui-builder:** forward to the permalink once a design is created ([#329](https://github.com/yschimke/compose-preview-server/issues/329)) ([21d6fac](https://github.com/yschimke/compose-preview-server/commit/21d6facf59062d98469d70cf57c656765c0d5515))
* **ui-builder:** generate a Wear widget's own Kotlin, not the fake container's ([#331](https://github.com/yschimke/compose-preview-server/issues/331)) ([7027196](https://github.com/yschimke/compose-preview-server/commit/7027196255b478fc46cd2cde1b7ee0c4c835fbb9))
* **ui-builder:** name a design in the path, not the query ([#327](https://github.com/yschimke/compose-preview-server/issues/327)) ([75bc3cb](https://github.com/yschimke/compose-preview-server/commit/75bc3cbeedb1d2dbba966b25121178cceef36cb7))
* **ui-builder:** resolve catalog enum values and property names for Compose export ([#349](https://github.com/yschimke/compose-preview-server/issues/349)) ([4ed6d45](https://github.com/yschimke/compose-preview-server/commit/4ed6d45040e672d789757799ece6ee925e3c207d))
* **ui-builder:** serve the bundle under a content prefix, cached immutably ([#326](https://github.com/yschimke/compose-preview-server/issues/326)) ([ab0f6ed](https://github.com/yschimke/compose-preview-server/commit/ab0f6edddf7e1cd06e4b9583bad061fd83a0b525))
* **ui-builder:** syntax-highlight the Code pane ([#335](https://github.com/yschimke/compose-preview-server/issues/335)) ([db046dc](https://github.com/yschimke/compose-preview-server/commit/db046dc52365a21e73d4c27cec446a9c377d3c60))
* **ui-builder:** the Hello and Weather Wear widgets as worked templates ([#323](https://github.com/yschimke/compose-preview-server/issues/323)) ([a25d7db](https://github.com/yschimke/compose-preview-server/commit/a25d7db67d3f5e8446df49787e6b7a4a67692b5d))


### Bug Fixes

* **ui-builder:** export the document type its own API is written in ([#348](https://github.com/yschimke/compose-preview-server/issues/348)) ([d58973b](https://github.com/yschimke/compose-preview-server/commit/d58973b08c424a9ac945f4dd54328e9ffacbe5d3))
* **ui-builder:** honour the arrangement and alignment the catalog declares ([#343](https://github.com/yschimke/compose-preview-server/issues/343)) ([344985b](https://github.com/yschimke/compose-preview-server/commit/344985be1f58e9ff0e3ab4d96357b2f7126faf58))
* **ui-builder:** model the Wear widget scaffold on WearWidgetContainer ([#325](https://github.com/yschimke/compose-preview-server/issues/325)) ([d439b94](https://github.com/yschimke/compose-preview-server/commit/d439b9434d5bc87bad7eb3e572f728fa283f5d8c))
* **ui-builder:** name each slot in the layers panel, and land the layer drag ([#334](https://github.com/yschimke/compose-preview-server/issues/334)) ([1b25d98](https://github.com/yschimke/compose-preview-server/commit/1b25d9829c903e0ed4638073891aa2fe284e25ed))
* **ui-builder:** point EditorLayerDragTest at the renamed capability fixture ([#347](https://github.com/yschimke/compose-preview-server/issues/347)) ([deb60f3](https://github.com/yschimke/compose-preview-server/commit/deb60f32d6a025f713f0a8ac324356d15412c677))
* **ui-builder:** report why a native render came back without a frame ([#330](https://github.com/yschimke/compose-preview-server/issues/330)) ([787a7be](https://github.com/yschimke/compose-preview-server/commit/787a7bef3a97f30a5594da028307eead7596cc99))

## [3.2.0](https://github.com/yschimke/compose-preview-server/compare/v3.1.0...v3.2.0) (2026-09-05)


### Features

* **ui-builder:** author with the catalog's published Remote Compose documents ([#317](https://github.com/yschimke/compose-preview-server/issues/317)) ([b4daa4f](https://github.com/yschimke/compose-preview-server/commit/b4daa4f18044a1f403d3d52bb8aa8538f6002ab9))
* **ui-builder:** build against a reference picture, and mark it up ([#318](https://github.com/yschimke/compose-preview-server/issues/318)) ([2bd0324](https://github.com/yschimke/compose-preview-server/commit/2bd03247a5f3bbe4bd093a351994c4007534a9f6))
* **ui-builder:** pick a renderer instead of always showing two ([#315](https://github.com/yschimke/compose-preview-server/issues/315)) ([0b18cdc](https://github.com/yschimke/compose-preview-server/commit/0b18cdc9993bdb496847434adfbd449bcc5d3d86))
* **ui-builder:** selectable overlays on the native render ([#319](https://github.com/yschimke/compose-preview-server/issues/319)) ([0a7e121](https://github.com/yschimke/compose-preview-server/commit/0a7e121f190419b50c6c5e98332971cb842f08e5))


### Bug Fixes

* **serve-web:** coalesce a slider drag into one render, and retry a busy one ([#320](https://github.com/yschimke/compose-preview-server/issues/320)) ([b740578](https://github.com/yschimke/compose-preview-server/commit/b7405784d03285dc28f5eda5019230bbe8b4e339))
* **ui-builder-export:** publish it, so compose-preview-serve resolves ([#316](https://github.com/yschimke/compose-preview-server/issues/316)) ([65ca48a](https://github.com/yschimke/compose-preview-server/commit/65ca48a1aef43d266216da0e5f3515e7eb6dd67d))

## [3.1.0](https://github.com/yschimke/compose-preview-server/compare/v3.0.0...v3.1.0) (2026-09-05)


### Features

* **mcp:** let an agent author, edit and export a UI-builder design ([#300](https://github.com/yschimke/compose-preview-server/issues/300)) ([e88b454](https://github.com/yschimke/compose-preview-server/commit/e88b4541660778f77e6b676f77250afbb04b9f64))
* **mcp:** move the MCP server into this repository ([#308](https://github.com/yschimke/compose-preview-server/issues/308)) ([26893fc](https://github.com/yschimke/compose-preview-server/commit/26893fc2f9a6e4393fc682588de6b26e0f30cb2f))
* **serve:** drive a local Gradle build through a build-host process ([#294](https://github.com/yschimke/compose-preview-server/issues/294)) ([25a337b](https://github.com/yschimke/compose-preview-server/commit/25a337bfade615cbf9bc7fba7e69e732c4e2647b))
* **serve:** let a visitor sign out of a GitHub-gated box ([#291](https://github.com/yschimke/compose-preview-server/issues/291)) ([d52e952](https://github.com/yschimke/compose-preview-server/commit/d52e952bf0bdc640d9ca676f23e2633567ebb634))
* **server:** give the binary a command surface, with `ui` for a local project ([#306](https://github.com/yschimke/compose-preview-server/issues/306)) ([5b73a7c](https://github.com/yschimke/compose-preview-server/commit/5b73a7c20f08a7e5c3bb12d3d6e9680bd16db507))
* **ui-builder-runtime:** enable explicitApi() and check an ABI dump ([#307](https://github.com/yschimke/compose-preview-server/issues/307)) ([d0caf5c](https://github.com/yschimke/compose-preview-server/commit/d0caf5c8028fecf0946eda08743ab25975866fcb))
* **ui-builder:** render a design with real Compose, tagged so it stays addressable ([#302](https://github.com/yschimke/compose-preview-server/issues/302)) ([b1b3a75](https://github.com/yschimke/compose-preview-server/commit/b1b3a75422b23d930834b84ff9e56b00cad4fa5f))
* **ui-builder:** show the host's native render beside the browser's canvas ([#304](https://github.com/yschimke/compose-preview-server/issues/304)) ([4c5a5d7](https://github.com/yschimke/compose-preview-server/commit/4c5a5d7c294c395e8bde00dab5d4d466edcfa4a0))
* **ui-builder:** show the Kotlin an export would write, beside the canvas ([#295](https://github.com/yschimke/compose-preview-server/issues/295)) ([465ba01](https://github.com/yschimke/compose-preview-server/commit/465ba012f37930a7a6a3b5b6a6092135dfdcb8e8))
* **ui-builder:** the editor and the export share one oracle ([#290](https://github.com/yschimke/compose-preview-server/issues/290)) ([7a31032](https://github.com/yschimke/compose-preview-server/commit/7a3103253a130c7f874953feecc58135d2bf966c))


### Bug Fixes

* **deploy:** ship the component record, so a packaged builder can export ([#305](https://github.com/yschimke/compose-preview-server/issues/305)) ([da5088b](https://github.com/yschimke/compose-preview-server/commit/da5088bec9d77924be41efa65edbf3f97c6080ab))
* **deps:** update compose-ai-tools ([#297](https://github.com/yschimke/compose-preview-server/issues/297)) ([346218c](https://github.com/yschimke/compose-preview-server/commit/346218c9de1d362dbf0f5dd4b4d186adc6a15200))
* **deps:** update compose-ai-tools to v1.79.0 ([#309](https://github.com/yschimke/compose-preview-server/issues/309)) ([6667119](https://github.com/yschimke/compose-preview-server/commit/66671198c60d9a95f4c40d74b88c5b06f7c68dba))
* **deps:** update dependency com.squareup.okio:okio-fakefilesystem to v3.18.2 ([#296](https://github.com/yschimke/compose-preview-server/issues/296)) ([e362c2d](https://github.com/yschimke/compose-preview-server/commit/e362c2d426da09b34a1790b596601ab4f0fdbf2a))
* **deps:** update dependency ee.schimke.composeai:rc-player-compose to v1.57.0 ([#298](https://github.com/yschimke/compose-preview-server/issues/298)) ([8af07c2](https://github.com/yschimke/compose-preview-server/commit/8af07c2dcd751815058b0c15dab25ecafcb87157))
* **deps:** update playwright monorepo to v1.63.0 ([#299](https://github.com/yschimke/compose-preview-server/issues/299)) ([3317303](https://github.com/yschimke/compose-preview-server/commit/3317303e48813a68c233ec34a0b2a5fa8c4eedd0))

## [3.0.0](https://github.com/yschimke/compose-preview-server/compare/v2.23.0...v3.0.0) (2026-09-05)


### ⚠ BREAKING CHANGES

* **render-host:** consume the render host from compose-ai-tools ([#289](https://github.com/yschimke/compose-preview-server/issues/289))

### Features

* **mcp:** answer history from the manifest the catalog load already holds ([#288](https://github.com/yschimke/compose-preview-server/issues/288)) ([3af5251](https://github.com/yschimke/compose-preview-server/commit/3af5251a3662fa963eaa6455589e88b55f913306))
* **mcp:** serve one preview's render timeline over catalog MCP ([#285](https://github.com/yschimke/compose-preview-server/issues/285)) ([7f21336](https://github.com/yschimke/compose-preview-server/commit/7f213366f7612d6dbf6e24a2a73d57c3d215ff03))
* **render-host:** consume the render host from compose-ai-tools ([#289](https://github.com/yschimke/compose-preview-server/issues/289)) ([dc4d440](https://github.com/yschimke/compose-preview-server/commit/dc4d4403dbf90c1a0718ac82da49821d0adc3b4c))
* **serve:** let a grant poll wait for the decision instead of being asked again ([#283](https://github.com/yschimke/compose-preview-server/issues/283)) ([9cab3c7](https://github.com/yschimke/compose-preview-server/commit/9cab3c7d2a69577666e4e4803057b09d3552617e))
* **ui-builder:** author the component record the Compose export needs ([#286](https://github.com/yschimke/compose-preview-server/issues/286)) ([d1570ad](https://github.com/yschimke/compose-preview-server/commit/d1570ad1fce745e3379416ed0a1a9ba410babcd8))


### Bug Fixes

* **playground:** render a desktop @Preview, and say which imports are read ([#287](https://github.com/yschimke/compose-preview-server/issues/287)) ([eb7c8b4](https://github.com/yschimke/compose-preview-server/commit/eb7c8b483eee223ea0a245b28a49e5ec9f3bb29d))

## [2.23.0](https://github.com/yschimke/compose-preview-server/compare/v2.22.0...v2.23.0) (2026-09-05)


### Features

* **mcp:** let a client with no credential discover the endpoint and ask for one ([#277](https://github.com/yschimke/compose-preview-server/issues/277)) ([37a8fbf](https://github.com/yschimke/compose-preview-server/commit/37a8fbf6ba5a0470078ba5ec48e4c2d55fbabcf2))
* **mcp:** tell a catalog MCP caller what its render actually did ([#276](https://github.com/yschimke/compose-preview-server/issues/276)) ([f217879](https://github.com/yschimke/compose-preview-server/commit/f2178791e4e50da7323b9565eea229b87319acec))

## [2.22.0](https://github.com/yschimke/compose-preview-server/compare/v2.21.0...v2.22.0) (2026-09-05)


### Features

* **image:** offer the images grant capability where the upload lane runs ([#272](https://github.com/yschimke/compose-preview-server/issues/272)) ([d1f075c](https://github.com/yschimke/compose-preview-server/commit/d1f075c0b30b21c6ef5285484359890d85fdad0e))
* **mcp:** serve the figma-svg vector export over catalog MCP ([#274](https://github.com/yschimke/compose-preview-server/issues/274)) ([c8ae68e](https://github.com/yschimke/compose-preview-server/commit/c8ae68ee92dbaae35c7f20f3b890af3ebf9b8ed0))
* **serve:** fire a one-handed gesture from the viewer ([#269](https://github.com/yschimke/compose-preview-server/issues/269)) ([2bf42dd](https://github.com/yschimke/compose-preview-server/commit/2bf42dd2703691273b49e47f68ab0c12e1d69a6f))


### Bug Fixes

* **ui-builder:** let the browser editor learn its authenticated actor ([#275](https://github.com/yschimke/compose-preview-server/issues/275)) ([98e30d5](https://github.com/yschimke/compose-preview-server/commit/98e30d585bdedca65fe445f12ba0803b77ce76d2))

## [2.21.0](https://github.com/yschimke/compose-preview-server/compare/v2.20.1...v2.21.0) (2026-09-04)


### Features

* **ui-builder:** pick a device frame from the catalog the renderer uses ([#264](https://github.com/yschimke/compose-preview-server/issues/264)) ([5ec9ab7](https://github.com/yschimke/compose-preview-server/commit/5ec9ab7fb0c0980222dc27809601bf413824434f))


### Bug Fixes

* **serve:** gate images on the repo it publishes to, and bake the playground compiler ([#268](https://github.com/yschimke/compose-preview-server/issues/268)) ([b8f6e4b](https://github.com/yschimke/compose-preview-server/commit/b8f6e4b8664e72d711c189c187eefbfc4ab84a1b))
* **ui-builder:** read a bound minLines without throwing out of the validator ([#266](https://github.com/yschimke/compose-preview-server/issues/266)) ([5a41231](https://github.com/yschimke/compose-preview-server/commit/5a41231ef5aeeba8a6a7b608599851dc8a37102d))
* **ui-builder:** undo and redo the whole history, not one step of it ([#267](https://github.com/yschimke/compose-preview-server/issues/267)) ([52464c2](https://github.com/yschimke/compose-preview-server/commit/52464c2fafc0bd6febba4c4a2d20939f6287d95f))

## [2.20.1](https://github.com/yschimke/compose-preview-server/compare/v2.20.0...v2.20.1) (2026-09-04)


### Performance Improvements

* **serve:** give pages a validator, and a declared-theme render a lifetime ([#259](https://github.com/yschimke/compose-preview-server/issues/259)) ([17388a2](https://github.com/yschimke/compose-preview-server/commit/17388a204daacf927e1ff73340373225272c9c45))
* **serve:** measure the compare wall viewport-first, and cache a bare player replay ([#261](https://github.com/yschimke/compose-preview-server/issues/261)) ([fab2cb7](https://github.com/yschimke/compose-preview-server/commit/fab2cb7caa88da0dd174366f5cbf1d79455f6ead))
* **serve:** score comparisons on a worker thread ([#262](https://github.com/yschimke/compose-preview-server/issues/262)) ([ecc6e81](https://github.com/yschimke/compose-preview-server/commit/ecc6e812d036a4c42dff1fca6649bef1d17a22b3))

## [2.20.0](https://github.com/yschimke/compose-preview-server/compare/v2.19.1...v2.20.0) (2026-09-04)


### Features

* **serve:** generate the Compose export from the discovered component record ([#236](https://github.com/yschimke/compose-preview-server/issues/236)) ([db56ba6](https://github.com/yschimke/compose-preview-server/commit/db56ba60e42cab169e1f021fe1d456e9566af5b1))
* **spec:** pick a colour off both sides of the spec lane ([#247](https://github.com/yschimke/compose-preview-server/issues/247)) ([20ab165](https://github.com/yschimke/compose-preview-server/commit/20ab1657ba6263639bd838b8966d6b7a0381b2f2))
* **ui-builder:** declare a screen's state when the design is created ([#245](https://github.com/yschimke/compose-preview-server/issues/245)) ([a605548](https://github.com/yschimke/compose-preview-server/commit/a6055489965a34e32a2a9584302b25562f27c8e0))
* **ui-builder:** filter the layers panel, and take every match at once ([#242](https://github.com/yschimke/compose-preview-server/issues/242)) ([9304fd8](https://github.com/yschimke/compose-preview-server/commit/9304fd8a30d79aa19cc575dbddb72f54f5cce36b))
* **ui-builder:** let the canvas run the screen you just wired up ([#243](https://github.com/yschimke/compose-preview-server/issues/243)) ([7d79d69](https://github.com/yschimke/compose-preview-server/commit/7d79d69ef6723b1397d7f2b6b83473f13bf89ddc))
* **ui-builder:** let the inspector see a state binding ([#244](https://github.com/yschimke/compose-preview-server/issues/244)) ([5b98d50](https://github.com/yschimke/compose-preview-server/commit/5b98d5048bbb0ec3fed0001056c3e52f6a804db2))
* **ui-builder:** make the builder usable for designing an interactive screen ([#238](https://github.com/yschimke/compose-preview-server/issues/238)) ([9f5cec2](https://github.com/yschimke/compose-preview-server/commit/9f5cec217e7107bc3e364347900aedff4771333b))
* **ui-builder:** make the catalog's layout properties editable ([#240](https://github.com/yschimke/compose-preview-server/issues/240)) ([7a000ac](https://github.com/yschimke/compose-preview-server/commit/7a000aca9c2566fa283930431b839b1821b37e07))
* **ui-builder:** make the editor's shortcuts findable, from one table ([#239](https://github.com/yschimke/compose-preview-server/issues/239)) ([92b67d0](https://github.com/yschimke/compose-preview-server/commit/92b67d0e0c6e6345e43660c63e26d5c84e66abee))


### Bug Fixes

* **deps:** update compose-ai-tools to v1.71.0 ([#258](https://github.com/yschimke/compose-preview-server/issues/258)) ([b802e4c](https://github.com/yschimke/compose-preview-server/commit/b802e4c134e09d5c6a1db0e1d06dd8680024f5c7))
* **deps:** update dependency ee.schimke.composeai:rc-player-compose to v1.56.1 ([#253](https://github.com/yschimke/compose-preview-server/issues/253)) ([badfabe](https://github.com/yschimke/compose-preview-server/commit/badfabe8865c825a715247ec61a0c59a38a71f15))
* **serve:** combine the preview menu and the catalog menu ([#256](https://github.com/yschimke/compose-preview-server/issues/256)) ([cd2c5b3](https://github.com/yschimke/compose-preview-server/commit/cd2c5b3a1c66901e6ddc487a146f89d1e01a0042))
* **serve:** let a preview grant replay a published player capture ([#246](https://github.com/yschimke/compose-preview-server/issues/246)) ([fec95d5](https://github.com/yschimke/compose-preview-server/commit/fec95d549a1d3e768d60a19b744c0e623aa2d9e6))
* **serve:** refresh the serve-web goldens for the spec lane's colour picker ([#250](https://github.com/yschimke/compose-preview-server/issues/250)) ([5725ff6](https://github.com/yschimke/compose-preview-server/commit/5725ff695673814f5168384fa406f0fcfd14ae0a))
* **serve:** resolve a call's agent grant once, not per gate ([#249](https://github.com/yschimke/compose-preview-server/issues/249)) ([a6951a3](https://github.com/yschimke/compose-preview-server/commit/a6951a3d46016c809a7f7f3f4057d5ae4655abe4))

## [2.19.1](https://github.com/yschimke/compose-preview-server/compare/v2.19.0...v2.19.1) (2026-09-03)


### Bug Fixes

* **serve:** answer unknown when no manifest records the capture player ([#233](https://github.com/yschimke/compose-preview-server/issues/233)) ([cf56799](https://github.com/yschimke/compose-preview-server/commit/cf56799618171d5b1ff68442b63cdd1ab08e2ddd))
* **serve:** make the theme choice per-tab, and apply it uniformly ([#234](https://github.com/yschimke/compose-preview-server/issues/234)) ([9e52e62](https://github.com/yschimke/compose-preview-server/commit/9e52e62f62a19f151f9c31bd05924ba16264b495))


### Performance Improvements

* **serve:** warm a catalog's thumbnails from the page build that missed ([#232](https://github.com/yschimke/compose-preview-server/issues/232)) ([2488c3d](https://github.com/yschimke/compose-preview-server/commit/2488c3d9cf5a9ca59314acfef15fbb9890c00ee3))

## [2.19.0](https://github.com/yschimke/compose-preview-server/compare/v2.18.2...v2.19.0) (2026-09-03)


### Features

* **serve:** band small front-page sections onto a shared row ([#228](https://github.com/yschimke/compose-preview-server/issues/228)) ([8154d86](https://github.com/yschimke/compose-preview-server/commit/8154d864792291d66309e74a484d6277d20f71e0))


### Bug Fixes

* **serve:** make the bare render the CMP Android one, and drop the param ([#226](https://github.com/yschimke/compose-preview-server/issues/226)) ([b5118e6](https://github.com/yschimke/compose-preview-server/commit/b5118e690b5fafe13ed80b45537f6890c35eaa55))


### Performance Improvements

* **serve:** draw the viewer's component drawer from the thumbnail lane ([#229](https://github.com/yschimke/compose-preview-server/issues/229)) ([2a0de4d](https://github.com/yschimke/compose-preview-server/commit/2a0de4dc2e55f167460a0c39f8e3e4e3fc367da3))

## [2.18.2](https://github.com/yschimke/compose-preview-server/compare/v2.18.1...v2.18.2) (2026-09-03)


### Bug Fixes

* **serve:** emit a parity locator from the viewer's report form ([#220](https://github.com/yschimke/compose-preview-server/issues/220)) ([995ee83](https://github.com/yschimke/compose-preview-server/commit/995ee83294bd3716cba3854997287ec25a53d931))
* **serve:** file no parity locator from the viewer's interactive lanes ([#225](https://github.com/yschimke/compose-preview-server/issues/225)) ([cf1606e](https://github.com/yschimke/compose-preview-server/commit/cf1606ee60431557db78e4f4fb0e6501dc385099))
* **serve:** keep a catalog's Remote Compose family on one line ([#219](https://github.com/yschimke/compose-preview-server/issues/219)) ([c263cc5](https://github.com/yschimke/compose-preview-server/commit/c263cc538ae529b71bd42dc914c50a858ce15b55))
* **serve:** keep the daemon's inspect layers and the hero crop's retry ([#224](https://github.com/yschimke/compose-preview-server/issues/224)) ([ab0602f](https://github.com/yschimke/compose-preview-server/commit/ab0602fd23c49528424f542bcd510ee94429c14a))
* **serve:** stop stamping the default player onto every preview url ([#218](https://github.com/yschimke/compose-preview-server/issues/218)) ([22ac32b](https://github.com/yschimke/compose-preview-server/commit/22ac32b5f44e4c04e6e9d3d6511de425ca6cbaea))


### Performance Improvements

* **serve:** let a .annotations request name the layers it will draw ([#227](https://github.com/yschimke/compose-preview-server/issues/227)) ([49cec02](https://github.com/yschimke/compose-preview-server/commit/49cec027cac8b9fce1a8c82724a5d8ff64cbb654))
* stop re-deriving catalog facts and waking daemons for published data ([#221](https://github.com/yschimke/compose-preview-server/issues/221)) ([544cfa1](https://github.com/yschimke/compose-preview-server/commit/544cfa164d6d94466c04e8870b732294e7117a5b))


### Reverts

* "fix(serve): stop stamping the default player onto every preview url" ([#223](https://github.com/yschimke/compose-preview-server/issues/223)) ([6a9e118](https://github.com/yschimke/compose-preview-server/commit/6a9e118a20a005e11806d25094e6743248e5179a))

## [2.18.1](https://github.com/yschimke/compose-preview-server/compare/v2.18.0...v2.18.1) (2026-09-03)


### Bug Fixes

* **deps:** take the compose-ai-tools release that names a curved run's font ([#210](https://github.com/yschimke/compose-preview-server/issues/210)) ([c10b966](https://github.com/yschimke/compose-preview-server/commit/c10b966cf84d11685102fcf24f482c223f506b0c))

## [2.18.0](https://github.com/yschimke/compose-preview-server/compare/v2.17.0...v2.18.0) (2026-09-03)


### Features

* **serve:** bake the cmp-jvm sidecar and give the java player a column ([#206](https://github.com/yschimke/compose-preview-server/issues/206)) ([6f8735d](https://github.com/yschimke/compose-preview-server/commit/6f8735d9a37373e6122324f96b28c0f2a28c5df4))


### Bug Fixes

* **serve:** cache a bare player selection like the published bytes it is ([#209](https://github.com/yschimke/compose-preview-server/issues/209)) ([eaf9f19](https://github.com/yschimke/compose-preview-server/commit/eaf9f192668195042e0b9376ec18021c60ec043b))

## [2.17.0](https://github.com/yschimke/compose-preview-server/compare/v2.16.1...v2.17.0) (2026-09-02)


### Features

* **serve:** fill the player wall from the document, not only the run ([#199](https://github.com/yschimke/compose-preview-server/issues/199)) ([dad03e1](https://github.com/yschimke/compose-preview-server/commit/dad03e1f7f3f7e24c53761c08b64a3001a57f0ed))


### Bug Fixes

* **serve:** attribute an import by the project it declares ([#203](https://github.com/yschimke/compose-preview-server/issues/203)) ([0132362](https://github.com/yschimke/compose-preview-server/commit/01323627647c7a6b87b7a7d70f2d2a9a8aa0649e))
* **serve:** follow the baked twin card instead of re-rendering a theme ([#192](https://github.com/yschimke/compose-preview-server/issues/192)) ([3839173](https://github.com/yschimke/compose-preview-server/commit/3839173679474d147a016d3a561ec0187c9d7164))
* **serve:** name the coordinate that resolved to the wrong bytes when a lane trips ([#193](https://github.com/yschimke/compose-preview-server/issues/193)) ([188f0be](https://github.com/yschimke/compose-preview-server/commit/188f0be306ef6b706046f17406467eb40fdad678))
* **serve:** never fill a live column that duplicates the baked one ([#200](https://github.com/yschimke/compose-preview-server/issues/200)) ([45857d9](https://github.com/yschimke/compose-preview-server/commit/45857d937ad12a6af76bb3087962df74db35f34e))
* **serve:** say which of the two reasons a player has no column ([#202](https://github.com/yschimke/compose-preview-server/issues/202)) ([fa8f898](https://github.com/yschimke/compose-preview-server/commit/fa8f898b0ef17879b43cd49471060f12d7d1184d))

## [2.16.1](https://github.com/yschimke/compose-preview-server/compare/v2.16.0...v2.16.1) (2026-09-02)


### Bug Fixes

* **deps:** update compose-ai-tools ([#190](https://github.com/yschimke/compose-preview-server/issues/190)) ([38da259](https://github.com/yschimke/compose-preview-server/commit/38da2593038500a5b4ce2e9017c8124451a344bb))
* **reporting:** file server bugs against compose-preview-server ([#183](https://github.com/yschimke/compose-preview-server/issues/183)) ([efa41c7](https://github.com/yschimke/compose-preview-server/commit/efa41c7f1b3a0132ea4098d6c00788b673f9dee6))
* **serve:** keep the design page's lane controls on screen ([#186](https://github.com/yschimke/compose-preview-server/issues/186)) ([80daf82](https://github.com/yschimke/compose-preview-server/commit/80daf821a8d171f98768bb9fe2c0e663cb796524))
* **serve:** name the Remote Compose players a run left out ([#188](https://github.com/yschimke/compose-preview-server/issues/188)) ([f8a88a0](https://github.com/yschimke/compose-preview-server/commit/f8a88a0a71c53950cc11b1cc7e6618ab56cf40cc))
* **serve:** replay the baked sticker for an untagged variant's own theme ([#185](https://github.com/yschimke/compose-preview-server/issues/185)) ([ca3539f](https://github.com/yschimke/compose-preview-server/commit/ca3539f83590bde6afff305369653505534c35d1))

## [2.16.0](https://github.com/yschimke/compose-preview-server/compare/v2.15.0...v2.16.0) (2026-09-02)


### Features

* **serve:** add authenticated catalog MCP ([#179](https://github.com/yschimke/compose-preview-server/issues/179)) ([363f8d2](https://github.com/yschimke/compose-preview-server/commit/363f8d221f6d4498ff41d16156f9baff71054e3c))


### Bug Fixes

* **reporting:** scope preview issue metadata ([#174](https://github.com/yschimke/compose-preview-server/issues/174)) ([9f5f295](https://github.com/yschimke/compose-preview-server/commit/9f5f2954fc7500a7c0ae140da5311dec553e7ad5))

## [2.15.0](https://github.com/yschimke/compose-preview-server/compare/v2.14.0...v2.15.0) (2026-09-02)


### Features

* **ui-builder:** add website design creation flow ([#167](https://github.com/yschimke/compose-preview-server/issues/167)) ([addb694](https://github.com/yschimke/compose-preview-server/commit/addb694482b3beadae052e8bbbb2968f6f73a692))


### Bug Fixes

* **deps:** update compose-ai-tools ([#169](https://github.com/yschimke/compose-preview-server/issues/169)) ([15026f4](https://github.com/yschimke/compose-preview-server/commit/15026f458246f1406ef1d4bc99114839837d4265))
* **deps:** update compose-ai-tools ([#176](https://github.com/yschimke/compose-preview-server/issues/176)) ([d0cd7e3](https://github.com/yschimke/compose-preview-server/commit/d0cd7e3dfe401c8ca01b05f0f0f54a590b7bdf1d))
* **serve:** upload catalog report captures ([#172](https://github.com/yschimke/compose-preview-server/issues/172)) ([d6407e0](https://github.com/yschimke/compose-preview-server/commit/d6407e072cb1784db71ce7addb72edb7872349b4))
* **ui-builder:** select an enabled creation catalog ([#171](https://github.com/yschimke/compose-preview-server/issues/171)) ([4f81ce3](https://github.com/yschimke/compose-preview-server/commit/4f81ce3666581f150250bb8e01f8f9437ebbd0c4))

## [2.14.0](https://github.com/yschimke/compose-preview-server/compare/v2.13.0...v2.14.0) (2026-09-01)


### Features

* **serve:** inspect component slots and properties ([#166](https://github.com/yschimke/compose-preview-server/issues/166)) ([e01e641](https://github.com/yschimke/compose-preview-server/commit/e01e64112567369153887e47252113172626b170))
* **ui-builder:** add catalog-scoped instances and Wear scaffolds ([#164](https://github.com/yschimke/compose-preview-server/issues/164)) ([83bc80e](https://github.com/yschimke/compose-preview-server/commit/83bc80e4c7be65b86473687a8c059aea121c0061))
* **ui-builder:** compose Remote Compose documents ([#163](https://github.com/yschimke/compose-preview-server/issues/163)) ([ddcc46e](https://github.com/yschimke/compose-preview-server/commit/ddcc46e97969f2203fe8679ec76a000f62c4d976))


### Bug Fixes

* **ui-builder:** hide theme metadata from properties ([#162](https://github.com/yschimke/compose-preview-server/issues/162)) ([3b1ceef](https://github.com/yschimke/compose-preview-server/commit/3b1ceef634871411368d0510d15f50f203ba36b7))
* **wasm:** gate native catalog by published version ([#165](https://github.com/yschimke/compose-preview-server/issues/165)) ([7562698](https://github.com/yschimke/compose-preview-server/commit/7562698754b6e4b186572f297f2d743b205c3807))

## [2.13.0](https://github.com/yschimke/compose-preview-server/compare/v2.12.0...v2.13.0) (2026-09-01)


### Features

* **ui-builder:** add Google icon property editing ([#153](https://github.com/yschimke/compose-preview-server/issues/153)) ([c05a79c](https://github.com/yschimke/compose-preview-server/commit/c05a79cb5b1152d0e051aadf3fe8302fedfe1457))
* **ui-builder:** add top-level theme builder ([#160](https://github.com/yschimke/compose-preview-server/issues/160)) ([369ea03](https://github.com/yschimke/compose-preview-server/commit/369ea03cd0cf4f9faee8a88f92f16622404af949))


### Bug Fixes

* **ui-builder:** make editor usable on mobile ([#158](https://github.com/yschimke/compose-preview-server/issues/158)) ([6153a90](https://github.com/yschimke/compose-preview-server/commit/6153a90f4219523792ea1134f7ca6076fe2689b2))

## [2.12.0](https://github.com/yschimke/compose-preview-server/compare/v2.11.0...v2.12.0) (2026-09-01)


### Features

* **ui-builder:** add screen environment controls ([#152](https://github.com/yschimke/compose-preview-server/issues/152)) ([b6d200b](https://github.com/yschimke/compose-preview-server/commit/b6d200bb9ae756306d8c57efcc2981a5aa0ed11b))
* **ui-builder:** add typed authoring inspector ([#150](https://github.com/yschimke/compose-preview-server/issues/150)) ([2362ba3](https://github.com/yschimke/compose-preview-server/commit/2362ba3c34cc23f1a470fe684becf30405a50161))


### Bug Fixes

* publish maximum-node design pages ([#149](https://github.com/yschimke/compose-preview-server/issues/149)) ([cd2d420](https://github.com/yschimke/compose-preview-server/commit/cd2d4208887c4317882fdf9e7fbec6d9af18ab47))
* **ui-builder:** replace renderer input shortcuts ([#151](https://github.com/yschimke/compose-preview-server/issues/151)) ([fdf7f02](https://github.com/yschimke/compose-preview-server/commit/fdf7f024af656375708556d0c797bb2fee7b78b5))

## [2.11.0](https://github.com/yschimke/compose-preview-server/compare/v2.10.0...v2.11.0) (2026-09-01)


### Features

* **serve:** compare paired catalogs in bulk ([#138](https://github.com/yschimke/compose-preview-server/issues/138)) ([ba58c1c](https://github.com/yschimke/compose-preview-server/commit/ba58c1cc0a4a1c6e792ad8e4fb3096fdc4e0e4ba))
* **ui-builder:** forward sandbox renderer input ([#140](https://github.com/yschimke/compose-preview-server/issues/140)) ([dbdbee5](https://github.com/yschimke/compose-preview-server/commit/dbdbee5e05b039bb35b39fb8800bc954d744e0d9))


### Bug Fixes

* **deploy:** align preview host daemon sidecars ([#139](https://github.com/yschimke/compose-preview-server/issues/139)) ([93b08b2](https://github.com/yschimke/compose-preview-server/commit/93b08b224089467902c105f0cd82c52e825f90cc))
* **deps:** update compose-ai-tools ([#144](https://github.com/yschimke/compose-preview-server/issues/144)) ([e6f102b](https://github.com/yschimke/compose-preview-server/commit/e6f102b8c4730b303c75b4ff40209f430fd09e8c))
* **deps:** update compose-preview-contracts to v2.3.0 ([#145](https://github.com/yschimke/compose-preview-server/issues/145)) ([4620b72](https://github.com/yschimke/compose-preview-server/commit/4620b72d6bed9d6f04b529e67142dacdfe259315))
* **deps:** update design-parity packages to v1.0.4 ([#142](https://github.com/yschimke/compose-preview-server/issues/142)) ([c25920f](https://github.com/yschimke/compose-preview-server/commit/c25920fdc815b148db9236ec1549e68f74471a2b))

## [2.10.0](https://github.com/yschimke/compose-preview-server/compare/v2.9.0...v2.10.0) (2026-09-01)


### Features

* **serve:** compare paired catalog references ([#137](https://github.com/yschimke/compose-preview-server/issues/137)) ([5d70daa](https://github.com/yschimke/compose-preview-server/commit/5d70daa07504cc13fedaf7302ca17f3102f97684))


### Bug Fixes

* **ui-builder:** consolidate mutable test clock ([2b7da62](https://github.com/yschimke/compose-preview-server/commit/2b7da6278a487759d088e97ef76581baaa149e82))

## [2.9.0](https://github.com/yschimke/compose-preview-server/compare/v2.8.0...v2.9.0) (2026-09-01)


### Features

* **ui-builder:** add recoverable persistence migration ([4bacc28](https://github.com/yschimke/compose-preview-server/commit/4bacc28b104e4fb45324b002d60f01b9d2d4db88))
* **ui-builder:** add sandboxed renderer runtime ([d0da863](https://github.com/yschimke/compose-preview-server/commit/d0da863958a8603996fe57ec2f29aa40a4f423c8))
* **ui-builder:** bound runtime pressure ([fd68850](https://github.com/yschimke/compose-preview-server/commit/fd688501132e6afd32e12c6a8d5119ff4d563d65))
* **ui-builder:** compile generated previews ([fd7ebfb](https://github.com/yschimke/compose-preview-server/commit/fd7ebfbef617dec4a06b398d80a5ea7b4c923042))
* **ui-builder:** enforce runtime quotas ([a99b124](https://github.com/yschimke/compose-preview-server/commit/a99b124de04480081c917e6373405b8e4b2e322f))
* **ui-builder:** host pinned renderer runtimes ([04f9492](https://github.com/yschimke/compose-preview-server/commit/04f9492b631b05df8e41e03c6f64642615f62677))
* **ui-builder:** show live collaborator presence ([a37cf07](https://github.com/yschimke/compose-preview-server/commit/a37cf07e37c176daba8320e4afb853f7d2a80d64))


### Bug Fixes

* reject truncated catalog inventories ([#134](https://github.com/yschimke/compose-preview-server/issues/134)) ([b34d2f9](https://github.com/yschimke/compose-preview-server/commit/b34d2f9a1be9e0cb16866ad92db9b1614c90c459))
* **server:** package desktop render sidecars ([92acd7e](https://github.com/yschimke/compose-preview-server/commit/92acd7e194157146cc8a8d5a059d255be4664f69))
* **ui-builder:** align compact Jetcaster fidelity ([80af87d](https://github.com/yschimke/compose-preview-server/commit/80af87d6cd8e7ed988d82bbab3a511c1c950c571))
* **ui-builder:** authenticate live browser sessions ([c2b1b60](https://github.com/yschimke/compose-preview-server/commit/c2b1b608fdd6076e33b3f909edb50061a55bab51))
* **ui-builder:** improve Jetcaster detail fidelity ([c16c96c](https://github.com/yschimke/compose-preview-server/commit/c16c96cc4b05c7c09e3bb6134f51f63f06f13a1e))

## [2.8.0](https://github.com/yschimke/compose-preview-server/compare/v2.7.0...v2.8.0) (2026-08-31)


### Features

* **ui-builder:** add authenticated design transport ([#103](https://github.com/yschimke/compose-preview-server/issues/103)) ([cdb93f0](https://github.com/yschimke/compose-preview-server/commit/cdb93f0c6ce662c34f08c8ec033b36a4bf002c32))
* **ui-builder:** add editor operation controls ([#100](https://github.com/yschimke/compose-preview-server/issues/100)) ([c043e65](https://github.com/yschimke/compose-preview-server/commit/c043e65720d15fd0b2383aa925c45bebb43ee6c1))
* **ui-builder:** add persistent collaboration service ([#106](https://github.com/yschimke/compose-preview-server/issues/106)) ([c4b844a](https://github.com/yschimke/compose-preview-server/commit/c4b844aaa2dfa8d483e86b4c7c039e43ed81e14d))
* **ui-builder:** add protocol client adapter ([#107](https://github.com/yschimke/compose-preview-server/issues/107)) ([f4092fd](https://github.com/yschimke/compose-preview-server/commit/f4092fdb2bcbebfd1286a097c904a37814ebc41f))
* **ui-builder:** add protocol service foundation ([#101](https://github.com/yschimke/compose-preview-server/issues/101)) ([cacf436](https://github.com/yschimke/compose-preview-server/commit/cacf436d5b82921b380a81dfb8fbd67bd9fc4b64))
* **ui-builder:** connect live browser sessions ([#109](https://github.com/yschimke/compose-preview-server/issues/109)) ([9075b2e](https://github.com/yschimke/compose-preview-server/commit/9075b2eaf281e524334f10c676a8025b57795763))
* **ui-builder:** share project-owned offline artwork ([#98](https://github.com/yschimke/compose-preview-server/issues/98)) ([d754472](https://github.com/yschimke/compose-preview-server/commit/d75447287c8a9522f36fb5d1c094a142b21ec13c))
* **ui-builder:** wire production persistence and exports ([#111](https://github.com/yschimke/compose-preview-server/issues/111)) ([bfe2099](https://github.com/yschimke/compose-preview-server/commit/bfe2099ad4afce708cec7d857fbf539085c1ec21))


### Bug Fixes

* **serve:** recover indexed image revision history ([#110](https://github.com/yschimke/compose-preview-server/issues/110)) ([0dfa8f4](https://github.com/yschimke/compose-preview-server/commit/0dfa8f41b35ba2f13a16a2bc4938bcf6587245f0))
* **ui-builder:** improve Jetcaster render fidelity ([#112](https://github.com/yschimke/compose-preview-server/issues/112)) ([174ed63](https://github.com/yschimke/compose-preview-server/commit/174ed63219765742102805a16552be3ba9336ab5))
* **ui-builder:** make restart exports deterministic ([#99](https://github.com/yschimke/compose-preview-server/issues/99)) ([d8757bb](https://github.com/yschimke/compose-preview-server/commit/d8757bb534258131e5e37f8accd45ac9b3093f37))
* **ui-builder:** preserve SVG typography provenance ([#105](https://github.com/yschimke/compose-preview-server/issues/105)) ([ae4da3c](https://github.com/yschimke/compose-preview-server/commit/ae4da3c4efa0c61b2c1fe519b38dcb7aa8545888))

## [2.7.0](https://github.com/yschimke/compose-preview-server/compare/v2.6.0...v2.7.0) (2026-08-31)


### Features

* **ui-builder:** add interactive Wasm editor ([#96](https://github.com/yschimke/compose-preview-server/issues/96)) ([8ddc7e2](https://github.com/yschimke/compose-preview-server/commit/8ddc7e2a13f25883658aa3f8dd150c56cd13f863))
* **ui-builder:** advance gate zero ([#88](https://github.com/yschimke/compose-preview-server/issues/88)) ([52c3e60](https://github.com/yschimke/compose-preview-server/commit/52c3e6078c1a33ba71a0aad3d233edff41964e43))
* **ui-builder:** harden SVG raster provenance ([#92](https://github.com/yschimke/compose-preview-server/issues/92)) ([28e7aee](https://github.com/yschimke/compose-preview-server/commit/28e7aee456de20f0e52324fbf024a91afaf250f2))
* **ui-builder:** host standalone preview ([#89](https://github.com/yschimke/compose-preview-server/issues/89)) ([ad59438](https://github.com/yschimke/compose-preview-server/commit/ad594385bbb973d510184b91b982a78a705a77d6))
* **ui-builder:** persist collaborative designs ([#91](https://github.com/yschimke/compose-preview-server/issues/91)) ([9e3f232](https://github.com/yschimke/compose-preview-server/commit/9e3f2327fea7d8798540caf901a2f23bfa1e8824))
* **ui-builder:** verify generated Compose export ([#93](https://github.com/yschimke/compose-preview-server/issues/93)) ([d563182](https://github.com/yschimke/compose-preview-server/commit/d563182c3d2d50457caace7d262c7298302aceb0))


### Bug Fixes

* **ui-builder:** preserve generated Compose fields ([#95](https://github.com/yschimke/compose-preview-server/issues/95)) ([7edb80b](https://github.com/yschimke/compose-preview-server/commit/7edb80be9adccf059af8f5f8bcb79c2b3e6b0f2c))
* **ui-builder:** serialize subscriber delivery ([#97](https://github.com/yschimke/compose-preview-server/issues/97)) ([c9a6a38](https://github.com/yschimke/compose-preview-server/commit/c9a6a385882e1838932a8e43ca6d1de2d89dbe84))

## [2.6.0](https://github.com/yschimke/compose-preview-server/compare/v2.5.0...v2.6.0) (2026-08-31)


### Features

* **serve:** add WebXR spatial preview viewer ([#81](https://github.com/yschimke/compose-preview-server/issues/81)) ([e4b7fdd](https://github.com/yschimke/compose-preview-server/commit/e4b7fdd9849ed2bd268d12b33f578b39025ce8f6))
* **ui-builder:** add native Confetti render slice ([#80](https://github.com/yschimke/compose-preview-server/issues/80)) ([9d0bae8](https://github.com/yschimke/compose-preview-server/commit/9d0bae8c128a506d10b1c280791aaee903a3b6da))
* **ui-builder:** add wave one foundations ([#86](https://github.com/yschimke/compose-preview-server/issues/86)) ([aa3c50d](https://github.com/yschimke/compose-preview-server/commit/aa3c50d5aa8773b79fcc407e6d48c6655320c1b7))
* **ui-builder:** adopt Jetcaster benchmark ([#82](https://github.com/yschimke/compose-preview-server/issues/82)) ([cf6468f](https://github.com/yschimke/compose-preview-server/commit/cf6468fbcd531a28574b964ef49f2e08e3202a47))
* **ui-builder:** render Jetcaster benchmark ([#84](https://github.com/yschimke/compose-preview-server/issues/84)) ([f79652f](https://github.com/yschimke/compose-preview-server/commit/f79652f00bc4375ebbc364820689f3a4ebb43d72))


### Bug Fixes

* **serve:** clear Kotlin compiler warnings ([#87](https://github.com/yschimke/compose-preview-server/issues/87)) ([fe2e59b](https://github.com/yschimke/compose-preview-server/commit/fe2e59bd3955804ea5ee62843778bcba9e9d03fe))
* **serve:** re-publish a registry catalog whose entry changed ([#78](https://github.com/yschimke/compose-preview-server/issues/78)) ([099661e](https://github.com/yschimke/compose-preview-server/commit/099661e522d1ff875acfd4438ec8cdb8fa00f9d5))
* **serve:** reserve spatial route ([#85](https://github.com/yschimke/compose-preview-server/issues/85)) ([0377b28](https://github.com/yschimke/compose-preview-server/commit/0377b28890a7faa4acd201a5613ad3a9ea174415))

## [2.5.0](https://github.com/yschimke/compose-preview-server/compare/v2.4.0...v2.5.0) (2026-08-31)


### Features

* **publish-config:** retire what the committed config no longer declares ([#75](https://github.com/yschimke/compose-preview-server/issues/75)) ([c3b5697](https://github.com/yschimke/compose-preview-server/commit/c3b5697394492e35f70f60bacc4343840119f78c))
* **wasm-ui:** add permalink navigation history ([#73](https://github.com/yschimke/compose-preview-server/issues/73)) ([274a105](https://github.com/yschimke/compose-preview-server/commit/274a105c7dee4cceb942d8eea7fc9b9205aae0c3))
* **wasm-ui:** preserve preview controls in permalinks ([#76](https://github.com/yschimke/compose-preview-server/issues/76)) ([75e54b2](https://github.com/yschimke/compose-preview-server/commit/75e54b2080f8929d1fdb9295b07b7023dce452d9))
* **wasm-ui:** scope browser routes to catalogs ([#71](https://github.com/yschimke/compose-preview-server/issues/71)) ([f7484e8](https://github.com/yschimke/compose-preview-server/commit/f7484e81d301d857a9e386f145ea6b4538093504))


### Bug Fixes

* **ci:** re-publish config when the reconcile script itself changes ([#77](https://github.com/yschimke/compose-preview-server/issues/77)) ([27d8df7](https://github.com/yschimke/compose-preview-server/commit/27d8df7f94ee0c9d9ea5096ba4509b42befc4f98))

## [2.4.0](https://github.com/yschimke/compose-preview-server/compare/v2.3.4...v2.4.0) (2026-08-31)


### Features

* **serve:** attribute an imported catalog to the project it came from ([#67](https://github.com/yschimke/compose-preview-server/issues/67)) ([c57bccf](https://github.com/yschimke/compose-preview-server/commit/c57bccf9cfee4b8f28945aa29a8fda2d4afa50ff))
* **serve:** report the catalog-registry nomination on /status ([#63](https://github.com/yschimke/compose-preview-server/issues/63)) ([194a151](https://github.com/yschimke/compose-preview-server/commit/194a1511a122854095817fff45226ba4d2697163))


### Bug Fixes

* **deploy:** restore the daemon sidecar flags a replaced JAVA_TOOL_OPTIONS drops ([#62](https://github.com/yschimke/compose-preview-server/issues/62)) ([64461fc](https://github.com/yschimke/compose-preview-server/commit/64461fc98ed276462a949de28f0cda7ac5c75868))
* **deploy:** serve the imported catalogs preview.coo.ee is missing ([#64](https://github.com/yschimke/compose-preview-server/issues/64)) ([904344d](https://github.com/yschimke/compose-preview-server/commit/904344d6af62b631bcdca7749f01f95db74d54c0))
* **viewer:** move the spec lane's pair when the compare source changes ([#66](https://github.com/yschimke/compose-preview-server/issues/66)) ([39efe43](https://github.com/yschimke/compose-preview-server/commit/39efe4377528dff5d795df8938de4ef135ba776a))

## [2.3.4](https://github.com/yschimke/compose-preview-server/compare/v2.3.3...v2.3.4) (2026-08-31)


### Bug Fixes

* **deps:** update design-parity packages to v1 ([#59](https://github.com/yschimke/compose-preview-server/issues/59)) ([ce3a611](https://github.com/yschimke/compose-preview-server/commit/ce3a611fe04fd7768c94b2054896a3ae348265c9))
* **serve:** say why a catalog's live lane could not start ([#61](https://github.com/yschimke/compose-preview-server/issues/61)) ([b048dbe](https://github.com/yschimke/compose-preview-server/commit/b048dbefb26402b7903b6ec4d92c5ef6b9e63e3a))

## [2.3.3](https://github.com/yschimke/compose-preview-server/compare/v2.3.2...v2.3.3) (2026-08-31)


### Bug Fixes

* **deploy:** bake the desktop live-daemon sidecar into the preview-host image ([#55](https://github.com/yschimke/compose-preview-server/issues/55)) ([9446061](https://github.com/yschimke/compose-preview-server/commit/9446061e8a6f8f91dcf500ef5b59624469bbb239))

## [2.3.2](https://github.com/yschimke/compose-preview-server/compare/v2.3.1...v2.3.2) (2026-08-31)


### Bug Fixes

* **deps:** update composeai.tools to v1.54.0 ([#51](https://github.com/yschimke/compose-preview-server/issues/51)) ([6f8613c](https://github.com/yschimke/compose-preview-server/commit/6f8613c096b5b70e7f5415fcb27545945b999f05))
* **deps:** update design-parity packages to v0.1.76 ([#50](https://github.com/yschimke/compose-preview-server/issues/50)) ([ff50d0b](https://github.com/yschimke/compose-preview-server/commit/ff50d0bd480bd394bfaba7b0ca4b6acf57cbd4eb))
* **serve:** re-verify a catalog when its producer becomes trusted ([#48](https://github.com/yschimke/compose-preview-server/issues/48)) ([4bf0809](https://github.com/yschimke/compose-preview-server/commit/4bf08094f7c84398465108df89b27e351361d4b2))
* **serve:** say why a catalog registry contributed nothing ([#49](https://github.com/yschimke/compose-preview-server/issues/49)) ([6d85209](https://github.com/yschimke/compose-preview-server/commit/6d852091ba591f78dca0fd024e5220d1bc97cad3))

## [2.3.1](https://github.com/yschimke/compose-preview-server/compare/v2.3.0...v2.3.1) (2026-08-30)


### Bug Fixes

* **serve:** do not read a catalog registry through raw's stale HEAD alias ([#44](https://github.com/yschimke/compose-preview-server/issues/44)) ([1fb3fb0](https://github.com/yschimke/compose-preview-server/commit/1fb3fb03736390b3985ed02204e94dec539f81c0))
* **serve:** read a catalog registry from HEAD first, and correct why ([#46](https://github.com/yschimke/compose-preview-server/issues/46)) ([7daee12](https://github.com/yschimke/compose-preview-server/commit/7daee1243839c125ff3b38228e0c5d02a6397d83))

## [2.3.0](https://github.com/yschimke/compose-preview-server/compare/v2.2.0...v2.3.0) (2026-08-30)


### Features

* **serve:** diff the derived layers across a cross-catalog pair ([#40](https://github.com/yschimke/compose-preview-server/issues/40)) ([e544e22](https://github.com/yschimke/compose-preview-server/commit/e544e22dfb2d017c765bc3584cf829c5257b5c7b))
* **serve:** discover catalogs from a nominated GitHub project ([#43](https://github.com/yschimke/compose-preview-server/issues/43)) ([d32c0e4](https://github.com/yschimke/compose-preview-server/commit/d32c0e4a4b578bbf467cdb23c4011819dbe687d6))


### Bug Fixes

* **wasm-ui:** skip a malformed font family instead of dropping every family ([#42](https://github.com/yschimke/compose-preview-server/issues/42)) ([f8c398b](https://github.com/yschimke/compose-preview-server/commit/f8c398b28147af5a1b4d4f0dad8936799a19348d))

## [2.2.0](https://github.com/yschimke/compose-preview-server/compare/v2.1.0...v2.2.0) (2026-08-30)


### Features

* extract the render host and preview history into :render-host ([#38](https://github.com/yschimke/compose-preview-server/issues/38)) ([78220db](https://github.com/yschimke/compose-preview-server/commit/78220db9317aea09d785f4d8ac895c326386eaed))
* **serve:** publish the design-pages join as JSON ([#36](https://github.com/yschimke/compose-preview-server/issues/36)) ([5cb4976](https://github.com/yschimke/compose-preview-server/commit/5cb497647614adcc2bca541a2c142f1b8be507ab))


### Bug Fixes

* **serve:** pair a cross-catalog sibling cell by cell ([#37](https://github.com/yschimke/compose-preview-server/issues/37)) ([2b3604f](https://github.com/yschimke/compose-preview-server/commit/2b3604f4e4844728d5f6e0dec634bca1ac78364a))

## [2.1.0](https://github.com/yschimke/compose-preview-server/compare/v2.0.0...v2.1.0) (2026-08-30)


### Features

* **serve:** onboard a GitHub project from its URL ([#10](https://github.com/yschimke/compose-preview-server/issues/10)) ([d010680](https://github.com/yschimke/compose-preview-server/commit/d010680892016547e35490ce24920811018140f6))
* **serve:** report the Compose previews in a pasted repository ([#34](https://github.com/yschimke/compose-preview-server/issues/34)) ([9c9c620](https://github.com/yschimke/compose-preview-server/commit/9c9c6202890e5b1083c6a2cebff42b2e154b88ab))


### Bug Fixes

* close the serve-web and native-catalog gaps re-homed from compose-ai-tools ([#32](https://github.com/yschimke/compose-preview-server/issues/32)) ([f2390d9](https://github.com/yschimke/compose-preview-server/commit/f2390d95dad5b20b9177c3a07aeb15a2b8f33ef2))
* **deps:** pin dependencies ([#19](https://github.com/yschimke/compose-preview-server/issues/19)) ([a523cd9](https://github.com/yschimke/compose-preview-server/commit/a523cd940043f626d655579276cfd746965277f6))
* **deps:** update composeai.tools to v1.53.1 ([#23](https://github.com/yschimke/compose-preview-server/issues/23)) ([4bce49c](https://github.com/yschimke/compose-preview-server/commit/4bce49c60fcedce712a6a1f06fe116f31161137d))
* publish the test fixtures under the artifactId's capability ([#22](https://github.com/yschimke/compose-preview-server/issues/22)) ([ddf65ef](https://github.com/yschimke/compose-preview-server/commit/ddf65efaf1609d258404037bd088c0cca216bfe5))

## [2.0.0](https://github.com/yschimke/compose-preview-server/compare/v1.51.0...v2.0.0) (2026-08-29)


### ⚠ BREAKING CHANGES

* version the standalone server from 2.0.0 ([#6](https://github.com/yschimke/compose-preview-server/issues/6))

### Features

* complete preview server release and deployment handoff ([#4](https://github.com/yschimke/compose-preview-server/issues/4)) ([cdbed4a](https://github.com/yschimke/compose-preview-server/commit/cdbed4ad259b32c981bdf2bdb0e8750aca3d8dca))
* establish standalone preview server repository ([be167f4](https://github.com/yschimke/compose-preview-server/commit/be167f4a98ab2fc928df6fbf5b8143c3ee59b776))
* establish standalone preview server repository ([09148d7](https://github.com/yschimke/compose-preview-server/commit/09148d77977bf7fed4f1df116a7e8b81423efb73))
* **figma:** extract native slot manifests ([31b0b80](https://github.com/yschimke/compose-preview-server/commit/31b0b80714f41dcadd2dd7e92cab9b9d4f5daa3a))
* **serve:** add native Wasm catalog and UI composer ([e5fc386](https://github.com/yschimke/compose-preview-server/commit/e5fc386bd0ed4672ea546db30b4f24e70375c0e2))
* sweep recent preview server changes ([7b8042f](https://github.com/yschimke/compose-preview-server/commit/7b8042f6af4877d1b708d60051a239f9f1a79050))
* version the standalone server from 2.0.0 ([#6](https://github.com/yschimke/compose-preview-server/issues/6)) ([3c9f3a9](https://github.com/yschimke/compose-preview-server/commit/3c9f3a9073e5b23de2059dea6427459647e796a8))


### Bug Fixes

* **deps:** consume compose-ai-tools 1.53.0 ([#5](https://github.com/yschimke/compose-preview-server/issues/5)) ([eddcddc](https://github.com/yschimke/compose-preview-server/commit/eddcddc6346ad05f89232558ef9ae61a173133ee))
* **deps:** consume compose-preview-contracts 2.1.0 ([#4798](https://github.com/yschimke/compose-preview-server/issues/4798)) ([6d56e63](https://github.com/yschimke/compose-preview-server/commit/6d56e637b7af57e7ae490db3b2c42062c3a48940))
* resolve visual harness assets from standalone server ([f271ae8](https://github.com/yschimke/compose-preview-server/commit/f271ae8e25dacfac9fbd6e4a3278fdf4abef7998))
* **serve:** snap the bug-report and colour-override fixes from compose-ai-tools ([#8](https://github.com/yschimke/compose-preview-server/issues/8)) ([2238017](https://github.com/yschimke/compose-preview-server/commit/2238017f43e0730f0a733cecdb72efe22d0dd68b))


### Performance Improvements

* split Vue bundles by web surface ([1b32a00](https://github.com/yschimke/compose-preview-server/commit/1b32a00234617364dec2df328c6fb020e04474a1))
