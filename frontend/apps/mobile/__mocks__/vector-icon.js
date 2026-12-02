const React = require('react');
const { Text } = require('react-native');

function makeIconSet() {
  return function Icon(props) {
    return React.createElement(Text, props, props.name ?? '');
  };
}

const IconSet = makeIconSet();

module.exports = IconSet;
module.exports.default = IconSet;
module.exports.__esModule = true;

// Also expose common named icon sets for other imports.
module.exports.MaterialIcons = IconSet;
module.exports.Ionicons = IconSet;
module.exports.FontAwesome = IconSet;
module.exports.Feather = IconSet;
module.exports.createIconSet = () => IconSet;