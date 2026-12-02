module.exports = {
  __esModule: true,
  default: {
    getCurrentPosition: jest.fn((success) =>
      success({ coords: { latitude: 6.5244, longitude: 3.3792, accuracy: 10 }, timestamp: Date.now() }),
    ),
    watchPosition: jest.fn(() => 1),
    clearWatch: jest.fn(),
    requestAuthorization: jest.fn(() => Promise.resolve('granted')),
    stopObserving: jest.fn(),
  },
  getCurrentPosition: jest.fn((success) =>
    success({ coords: { latitude: 6.5244, longitude: 3.3792, accuracy: 10 }, timestamp: Date.now() }),
  ),
  watchPosition: jest.fn(() => 1),
  clearWatch: jest.fn(),
  requestAuthorization: jest.fn(() => Promise.resolve('granted')),
};