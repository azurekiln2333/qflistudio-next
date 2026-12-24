/*
 * Shared state for the interop bridge ability.
 *
 * StudioInterop owns the event sink; this module exposes the one operation the
 * bridge ability needs without letting it reach into channel internals. Keeping
 * the lookup in one place also means a future second bridge entry point cannot
 * invent its own allowlist.
 */
import { common } from '@kit.AbilityKit';
import { FlutterEngine } from '@ohos/flutter_ohos';
import {
  acceptBridgeCallback,
  hostEngine,
} from './StudioInterop';

/**
 * Forwards one callback Want if its system-injected receiver identity and the
 * session it binds are both valid.
 *
 * [engine] and [context] are unused on purpose: the sink lives in
 * StudioInterop, which the host ability configured. Passing them keeps the call
 * site honest about what it has, and gives a future refactor a local place to
 * require an engine without introducing a second allowlist.
 */
export function forwardBridgeCallback(
  want: Object,
  engine: FlutterEngine | null,
  context: Object,
): boolean {
  void engine;
  void context;
  return acceptBridgeCallback(want as Object);
}

/** The engine the host ability created, or null before Dart is running. */
export function bridgeHostEngine(ability: Object): FlutterEngine | null {
  return hostEngine(ability as common.Context);
}
