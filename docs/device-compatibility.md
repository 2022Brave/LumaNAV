# Device compatibility

## Palm Bay 1000 baseline

The LumaSense report records runtime API 28 (the displayed Android version says 11), 3,814 MiB RAM, 1,280 × 800 at 60 Hz, 288 dpi, OpenGL ES 3.2, GPS/network/passive providers and no Android-visible sensors. Runtime API and available resources determine behavior. The reported device name and marketing Android version are not used as capability flags.

The existing constrained-device policy caps map work at 30 FPS on this class of hardware. Android thermal status is unavailable before API 29, so unknown thermal status is never interpreted as cool. Ambient light falls back to the clock when no light sensor is available. GPS remains subject to permissions and fix quality. Screen refresh and map FPS are independent.

The passive CAN capture received zero events over approximately 37 seconds. This does not establish that CAN is inaccessible. No RPM, tyre pressure, climate or other vehicle readings are inferred from package names. Bluetooth OBD support requires a separate adapter integration and device testing.

## Tablets

The Drive screen uses the available window in dp. Windows with a shorter dimension of at least 600 dp and a longer dimension of at least 840 dp distribute guidance, media and speed around the map. Smaller windows retain the compact layout, including split-screen windows. Display refresh selection follows supported modes at the current resolution in adaptive mode. With known normal thermal status, adaptive map work may use up to 120 FPS, subject to the actual active display refresh and measured rendering cadence. Heat, battery saver, memory pressure, AOD and user motion preferences can reduce workload.

## Validation

On the head unit, check cold start, GPS acquisition and recovery, route guidance, landscape touch targets, day/night fallback, sleep/wake and media controls. On a tablet, check portrait, landscape, split screen, display refresh changes, sustained map rendering, heat and battery saver. The OS decides the actual refresh rate. Physical-device testing remains necessary.
