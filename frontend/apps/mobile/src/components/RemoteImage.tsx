import React, { useState } from 'react';
import { Image, Text, View } from 'react-native';
import { colors } from '../theme';
import { resolveAssetUrl } from '../utils/assets';

/** Image with a graceful initials fallback (bad URL, offline, missing ref). */
export function RemoteImage({
  uri,
  size,
  radius = 12,
  fallback,
  fontSize,
}: {
  uri?: string | null;
  size: number;
  radius?: number;
  fallback: string;
  fontSize?: number;
}) {
  const [failed, setFailed] = useState(false);
  const url = resolveAssetUrl(uri);
  return (
    <View style={{ width: size, height: size, borderRadius: radius, overflow: 'hidden', backgroundColor: colors.surfaceHighest, alignItems: 'center', justifyContent: 'center' }}>
      {url && !failed ? (
        <Image source={{ uri: url }} style={{ width: size, height: size }} resizeMode="cover" onError={() => setFailed(true)} accessibilityIgnoresInvertColors />
      ) : (
        <Text style={{ color: colors.primary, fontSize: fontSize ?? size * 0.36, fontWeight: '800' }}>{fallback}</Text>
      )}
    </View>
  );
}
