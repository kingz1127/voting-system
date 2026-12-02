module.exports = {
  preset: 'react-native',
  setupFilesAfterEnv: [
    '@testing-library/react-native/extend-expect',
    '<rootDir>/jest.setup.js',
  ],
  transformIgnorePatterns: [
    'node_modules/(?!(?:' +
      'react-native' +
      '|@react-native' +
      '|@react-native-community' +
      '|react-native-geolocation-service' +
      '|react-native-keychain' +
      '|react-native-reanimated' +
      '|react-native-safe-area-context' +
      '|react-native-screens' +
      '|react-native-vector-icons' +
      '|@react-navigation' +
      '|react-redux' +
      '|@reduxjs' +
      '|redux' +
      '|immer' +
      '|reselect' +
      '|@tanstack' +
      '|@stomp' +
      '|sockjs-client' +
      '|@nv' +
      ')/)',
  ],
  moduleNameMapper: {
    '^@nv/shared$': '<rootDir>/../../shared',
    '^react-native-safe-area-context$': '<rootDir>/__mocks__/safe-area-context.js',
    '^@react-native-community/netinfo$': '<rootDir>/__mocks__/netinfo.js',
    '^react-native-keychain$': '<rootDir>/__mocks__/keychain.js',
    '^expo-constants$': '<rootDir>/__mocks__/expo-constants.js',
  },
};
