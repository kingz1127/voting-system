const React = require('react');

const inset = { top: 0, right: 0, bottom: 0, left: 0 };
const frame = { x: 0, y: 0, width: 390, height: 844 };

module.exports = {
  __esModule: true,
  SafeAreaProvider: ({ children }) => React.createElement(React.Fragment, null, children),
  SafeAreaView: ({ children }) => React.createElement(React.Fragment, null, children),
  SafeAreaInsetsContext: React.createContext(inset),
  SafeAreaFrameContext: React.createContext(frame),
  useSafeAreaInsets: () => inset,
  useSafeAreaFrame: () => frame,
  initialWindowMetrics: { insets: inset, frame },
};