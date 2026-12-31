# OBD-II reader compatibility probe

The Vehicle Status tile now supports a user-initiated single reading session
for a paired Bluetooth Classic / dual-mode reader that exposes authenticated
RFCOMM Serial Port Profile and understands ELM commands. This is an experimental
compatibility probe, not a validated live instrument cluster.

- While safely parked, pair the actual OBD adapter via Android settings. Open
  Home → Vehicle Status, grant Bluetooth access if prompted, select that adapter,
  then tap Read OBD-II snapshot. Use the vehicle manufacturer's instructions for
  diagnostic access and safe ignition state.
- Only fixed ELM setup commands and SAE OBD-II Mode 01 current-data requests
  are permitted. No actuator tests, writing, security access, coding, clearing
  fault codes, broad CAN monitoring or OEM-specific commands.
- Supported PID bitmasks gate data requests. RPM, ECU speed, coolant temperature,
  engine load, intake air, throttle, fuel level and module voltage appear only
  from structurally valid matching replies. Contradictory replies, malformed
  data, absent PIDs and failed responses are not converted to fabricated values.
- A maximum total request timeout closes the socket. Leaving the page or
  backgrounding the launcher cancels the probe and clears readings. No background
  connection, storage, automatic retry or synchronization to other apps.
- BLE-only adapters, adapters requiring proprietary GATT services or insecure
  RFCOMM sockets and OEM-locked HU Bluetooth are not supported by this probe.
  The specific reader model and physical verification are still needed.

## Physical acceptance
1. Connect and disconnect from the real reader on Palm Bay and phone.
2. Verify each displayed metric against a trusted diagnostic tool while parked.
3. Confirm no data is shown after cancellation, background, timeout, permission
   denial, adapter unplug or malformed/missing replies.
4. Verify paired-but-not-vehicle-connected behavior and ignition-off behavior.
5. Only after compatibility is verified, design a separate opt-in live data
   session; do not use this snapshot as a primary speedometer or warning system.

Protocol reference: standard OBD-II Mode 01 PIDs and the ELM327 adapter
documentation. Transport reference: Android BluetoothSocket API.
