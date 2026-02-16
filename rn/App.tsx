import React, { useCallback, useEffect, useRef, useState } from 'react';
import {
  Alert,
  NativeEventEmitter,
  NativeModules,
  Platform,
  Pressable,
  requireNativeComponent,
  SafeAreaView,
  ScrollView,
  StatusBar,
  StyleSheet,
  Text,
  View,
  ViewProps,
} from 'react-native';

type UnityCommandStatus = 'queued' | 'sent';

type UnityCommandResult = {
  status?: UnityCommandStatus;
  pendingCount?: number;
};

type UnityBridgeState = {
  unityReady?: boolean;
  unityHostLifecycleKnown?: boolean;
  unityHostResumed?: boolean;
  pendingCommandCount?: number;
  pendingEventCount?: number;
};

type UnityBridgeType = {
  sendCommand: (
    gameObject: string,
    methodName: string,
    payload: string,
  ) => Promise<UnityCommandResult | null>;
  openUnityActivity?: () => Promise<void>;
  getBridgeState?: () => Promise<UnityBridgeState | null>;
  addListener: (eventName: string) => void;
  removeListeners: (count: number) => void;
};

type UnityNativeEvent = {
  eventName?: string;
  payload?: string;
};

type UnityPlayerViewProps = ViewProps & {
  isPaused?: boolean;
};

type UnityEventName =
  | 'UnityReady'
  | 'AvatarRotated'
  | 'AnimationChanged'
  | 'AnimationFinished'
  | 'InteractionTriggered'
  | 'Unknown';

type UnityCommand = {
  gameObject: string;
  methodName: string;
  payload: string;
};

type EventStats = {
  readyCount: number;
  rotatedCount: number;
  animationChangedCount: number;
  animationFinishedCount: number;
  interactionCount: number;
  lastDegrees: number | null;
  lastClip: string;
  lastInteraction: string;
};

type PersistedUiState = {
  events: string[];
  unityReady: boolean;
  queuedCount: number;
  stats: EventStats;
  clipPresetIndex: number;
};

const UNITY_EVENT_CHANNEL = 'UnityEvent';
const UNITY_BRIDGE_GAME_OBJECT = 'UnityBridgeGateway';
const MAX_EVENT_LOG_ITEMS = 20;

const UNITY_METHODS = {
  rotateAvatar: 'RotateAvatar',
  playAnimation: 'PlayAnimation',
} as const;

const UNITY_CLIP_PRESETS = [
  'Punching',
  'Capoeira',
  'Taunt',
  'Brutal_Hit',
  'Defeated',
  'Fight_Idle',
] as const;

const INITIAL_STATS: EventStats = {
  readyCount: 0,
  rotatedCount: 0,
  animationChangedCount: 0,
  animationFinishedCount: 0,
  interactionCount: 0,
  lastDegrees: null,
  lastClip: '-',
  lastInteraction: '-',
};

const createInitialStats = (): EventStats => ({ ...INITIAL_STATS });

const persistedUiState: PersistedUiState = {
  events: [],
  unityReady: false,
  queuedCount: 0,
  stats: createInitialStats(),
  clipPresetIndex: 0,
};

const { UnityBridge } = NativeModules as { UnityBridge?: UnityBridgeType };

const getUnityPlayerViewNative = () => {
  if (Platform.OS !== 'android') {
    return null;
  }

  const cacheKey = '__RN_UNITY_PLAYER_VIEW_NATIVE__';
  const globalCache = globalThis as Record<string, unknown>;
  const cached = globalCache[cacheKey];
  if (cached) {
    return cached as ReturnType<typeof requireNativeComponent<UnityPlayerViewProps>>;
  }

  const component = requireNativeComponent<UnityPlayerViewProps>('UnityPlayerView');
  globalCache[cacheKey] = component;
  return component;
};

const UnityPlayerViewNative = getUnityPlayerViewNative();

const appendEvent = (events: string[], item: string): string[] =>
  [item, ...events].slice(0, MAX_EVENT_LOG_ITEMS);

const safeParsePayload = (payload: string | undefined): Record<string, unknown> => {
  if (!payload) return {};
  try {
    return JSON.parse(payload) as Record<string, unknown>;
  } catch {
    return {};
  }
};

const toEventName = (eventName: string | undefined): UnityEventName => {
  if (!eventName) return 'Unknown';
  if (
    eventName === 'UnityReady' ||
    eventName === 'AvatarRotated' ||
    eventName === 'AnimationChanged' ||
    eventName === 'AnimationFinished' ||
    eventName === 'InteractionTriggered'
  ) {
    return eventName;
  }
  return 'Unknown';
};

export default function App() {
  const [events, setEvents] = useState<string[]>(() => [...persistedUiState.events]);
  const [unityReady, setUnityReady] = useState<boolean>(() => persistedUiState.unityReady);
  const [queuedCount, setQueuedCount] = useState<number>(() => persistedUiState.queuedCount);
  const [stats, setStats] = useState<EventStats>(() => ({ ...persistedUiState.stats }));

  const clipPresetIndexRef = useRef(persistedUiState.clipPresetIndex);

  useEffect(() => {
    persistedUiState.events = events;
  }, [events]);

  useEffect(() => {
    persistedUiState.unityReady = unityReady;
  }, [unityReady]);

  useEffect(() => {
    persistedUiState.queuedCount = queuedCount;
  }, [queuedCount]);

  useEffect(() => {
    persistedUiState.stats = stats;
  }, [stats]);

  const logEvent = useCallback((text: string) => {
    setEvents(prev => appendEvent(prev, text));
  }, []);

  const updateStatsFromUnityEvent = useCallback((eventName: UnityEventName, payload: string) => {
    const parsed = safeParsePayload(payload);

    setStats(prev => {
      if (eventName === 'UnityReady') {
        return { ...prev, readyCount: prev.readyCount + 1 };
      }

      if (eventName === 'AvatarRotated') {
        const degrees =
          typeof parsed.degrees === 'number'
            ? parsed.degrees
            : typeof parsed.deltaDegrees === 'number'
              ? parsed.deltaDegrees
              : prev.lastDegrees;
        return {
          ...prev,
          rotatedCount: prev.rotatedCount + 1,
          lastDegrees: degrees ?? null,
        };
      }

      if (eventName === 'AnimationChanged') {
        const clip = typeof parsed.clip === 'string' && parsed.clip.length > 0 ? parsed.clip : prev.lastClip;
        return {
          ...prev,
          animationChangedCount: prev.animationChangedCount + 1,
          lastClip: clip,
        };
      }

      if (eventName === 'AnimationFinished') {
        const clip = typeof parsed.clip === 'string' && parsed.clip.length > 0 ? parsed.clip : prev.lastClip;
        return {
          ...prev,
          animationFinishedCount: prev.animationFinishedCount + 1,
          lastClip: clip,
        };
      }

      if (eventName === 'InteractionTriggered') {
        const interaction =
          typeof parsed.id === 'string'
            ? parsed.id
            : typeof parsed.name === 'string'
              ? parsed.name
              : prev.lastInteraction;
        return {
          ...prev,
          interactionCount: prev.interactionCount + 1,
          lastInteraction: interaction,
        };
      }

      return prev;
    });
  }, []);

  const syncBridgeState = useCallback(async () => {
    if (!UnityBridge?.getBridgeState) return;

    try {
      const bridgeState = await UnityBridge.getBridgeState();
      if (!bridgeState) return;

      setUnityReady(bridgeState.unityReady === true);
      if (typeof bridgeState.pendingCommandCount === 'number') {
        setQueuedCount(bridgeState.pendingCommandCount);
      }
    } catch (error) {
      logEvent(`Bridge state sync failed: ${String(error)}`);
    }
  }, [logEvent]);

  const sendCommandNow = useCallback(async (command: UnityCommand) => {
    if (!UnityBridge?.sendCommand) {
      throw new Error('sendCommand is not available');
    }

    const result = await UnityBridge.sendCommand(command.gameObject, command.methodName, command.payload);
    const status = result?.status === 'queued' ? 'queued' : 'sent';
    if (typeof result?.pendingCount === 'number') {
      setQueuedCount(result.pendingCount);
    }
    logEvent(`RN ${status} -> ${command.methodName}: ${command.payload}`);
  }, [logEvent]);

  const sendUnityCommand = useCallback((methodName: string, payload: string) => {
    if (!UnityBridge?.sendCommand) {
      Alert.alert('Unity bridge is missing', 'sendCommand is not available.');
      return;
    }

    const command: UnityCommand = {
      gameObject: UNITY_BRIDGE_GAME_OBJECT,
      methodName,
      payload,
    };

    sendCommandNow(command).catch(error => {
      Alert.alert('Failed to send command', String(error));
    });
  }, [sendCommandNow]);

  const rotateAvatar = (degrees: number) => {
    sendUnityCommand(UNITY_METHODS.rotateAvatar, JSON.stringify({ degrees }));
  };

  const playPresetAnimation = () => {
    const clip = UNITY_CLIP_PRESETS[clipPresetIndexRef.current % UNITY_CLIP_PRESETS.length];
    clipPresetIndexRef.current += 1;
    persistedUiState.clipPresetIndex = clipPresetIndexRef.current;
    sendUnityCommand(UNITY_METHODS.playAnimation, JSON.stringify({ clip }));
  };

  useEffect(() => {
    syncBridgeState().catch(error => {
      logEvent(`Bridge state sync failed: ${String(error)}`);
    });
  }, [logEvent, syncBridgeState]);

  useEffect(() => {
    if (!UnityBridge) return;

    const emitter = new NativeEventEmitter(UnityBridge as never);
    const subscription = emitter.addListener(UNITY_EVENT_CHANNEL, (nativeEvent: UnityNativeEvent) => {
      const eventName = toEventName(nativeEvent.eventName);
      const payload = nativeEvent.payload ?? '';

      logEvent(`${eventName}: ${payload}`);
      updateStatsFromUnityEvent(eventName, payload);

      if (eventName !== 'Unknown') {
        setUnityReady(true);
      }

      if (eventName === 'UnityReady') {
        syncBridgeState().catch(error => {
          logEvent(`Bridge state sync failed: ${String(error)}`);
        });
      }
    });

    return () => subscription.remove();
  }, [logEvent, syncBridgeState, updateStatsFromUnityEvent]);

  return (
    <SafeAreaView style={styles.root}>
      <StatusBar barStyle="light-content" />
      <View style={styles.container}>
        <Text style={styles.title}>Unity Bridge (Embedded)</Text>

        <View style={styles.unityViewport}>
          {UnityPlayerViewNative ? (
            <UnityPlayerViewNative style={styles.unityPlayer} />
          ) : (
            <View style={styles.unityUnsupported}>
              <Text style={styles.statusText}>Embedded Unity is available only on Android.</Text>
            </View>
          )}
        </View>

        <Text style={styles.statusText}>
          {unityReady ? 'Unity status: READY' : 'Unity status: WAITING_FOR_READY'}
        </Text>
        <Text style={styles.statusText}>Queued commands: {queuedCount}</Text>
        <Text style={styles.statusText}>UnityReady events: {stats.readyCount}</Text>

        <Pressable style={styles.commandButton} onPress={() => rotateAvatar(45)}>
          <Text style={styles.buttonText}>{'RN -> Unity: Rotate'}</Text>
        </Pressable>

        <Pressable style={styles.commandButton} onPress={playPresetAnimation}>
          <Text style={styles.buttonText}>{'RN -> Unity: Play Preset Clip'}</Text>
        </Pressable>

        <View style={styles.statsBox}>
          <Text style={styles.statLine}>AvatarRotated count: {stats.rotatedCount}</Text>
          <Text style={styles.statLine}>
            Last degrees: {stats.lastDegrees === null ? '-' : String(stats.lastDegrees)}
          </Text>
          <Text style={styles.statLine}>AnimationChanged count: {stats.animationChangedCount}</Text>
          <Text style={styles.statLine}>
            AnimationFinished count: {stats.animationFinishedCount}
          </Text>
          <Text style={styles.statLine}>Last clip: {stats.lastClip}</Text>
          <Text style={styles.statLine}>InteractionTriggered count: {stats.interactionCount}</Text>
          <Text style={styles.statLine}>Last interaction: {stats.lastInteraction}</Text>
        </View>

        <Text style={styles.eventsTitle}>Unity -&gt; RN events</Text>
        <ScrollView style={styles.eventsBox} contentContainerStyle={styles.eventsContent}>
          {events.length === 0 ? (
            <Text style={styles.eventText}>No events yet</Text>
          ) : (
            events.map((item, idx) => (
              <Text key={`${item}-${idx}`} style={styles.eventText}>
                {item}
              </Text>
            ))
          )}
        </ScrollView>
      </View>
    </SafeAreaView>
  );
}

const styles = StyleSheet.create({
  root: { flex: 1, backgroundColor: '#0b1220' },
  container: { flex: 1, alignItems: 'center', paddingHorizontal: 18, paddingVertical: 16, gap: 14 },
  title: { color: '#f8fafc', fontSize: 28, fontWeight: '700' },
  statusText: { color: '#cbd5e1', fontSize: 13 },
  unityViewport: {
    width: '100%',
    maxWidth: 360,
    height: 340,
    backgroundColor: '#020617',
    borderRadius: 12,
    borderWidth: 1,
    borderColor: '#334155',
    overflow: 'hidden',
  },
  unityPlayer: { flex: 1 },
  unityUnsupported: {
    flex: 1,
    alignItems: 'center',
    justifyContent: 'center',
    paddingHorizontal: 16,
  },
  commandButton: {
    backgroundColor: '#1e293b',
    borderRadius: 12,
    paddingHorizontal: 16,
    paddingVertical: 11,
    width: '100%',
    maxWidth: 360,
  },
  buttonText: { color: '#fff', fontSize: 15, fontWeight: '600' },
  statsBox: {
    width: '100%',
    maxWidth: 360,
    backgroundColor: '#0f172a',
    borderRadius: 12,
    borderWidth: 1,
    borderColor: '#334155',
    padding: 10,
    gap: 4,
  },
  statLine: { color: '#cbd5e1', fontSize: 13 },
  eventsTitle: { color: '#e2e8f0', fontSize: 16, fontWeight: '600', marginTop: 8 },
  eventsBox: {
    width: '100%',
    maxWidth: 360,
    maxHeight: 190,
    backgroundColor: '#111827',
    borderRadius: 12,
    borderWidth: 1,
    borderColor: '#334155',
  },
  eventsContent: { padding: 10, gap: 6 },
  eventText: { color: '#cbd5e1', fontSize: 13 },
});
