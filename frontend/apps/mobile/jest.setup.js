/* global jest */

// Vector icons: mock every subpath so Icon.tsx never loads the real ESM dist.
jest.mock('react-native-vector-icons/MaterialIcons', () => {
  const React = require('react');
  const { Text } = require('react-native');
  const Icon = (props) => React.createElement(Text, props, props.name ?? '');
  return { __esModule: true, default: Icon };
});
jest.mock('react-native-vector-icons/MaterialCommunityIcons', () => {
  const React = require('react');
  const { Text } = require('react-native');
  const Icon = (props) => React.createElement(Text, props, props.name ?? '');
  return { __esModule: true, default: Icon };
});
jest.mock('react-native-vector-icons', () => {
  const React = require('react');
  const { Text } = require('react-native');
  const Icon = (props) => React.createElement(Text, props, props.name ?? '');
  return { __esModule: true, default: Icon, MaterialIcons: Icon };
});

// Geolocation native module
jest.mock('react-native-geolocation-service', () => ({
  __esModule: true,
  default: {
    getCurrentPosition: (success) =>
      success({ coords: { latitude: 6.5244, longitude: 3.3792, accuracy: 10 }, timestamp: Date.now() }),
    watchPosition: () => 1,
    clearWatch: () => {},
    requestAuthorization: () => Promise.resolve('granted'),
  },
}));