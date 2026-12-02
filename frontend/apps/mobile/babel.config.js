// module.exports = {
//   presets: ['babel-preset-expo'],
//   plugins: [
//     // react-native-reanimated plugin MUST be last
//     'react-native-reanimated/plugin',
//     [
//       'module-resolver',
//       {
//         alias: {
//           '@nv/shared': '../../shared',
//         },
//       },
//     ],
//   ],
// };


module.exports = {
  presets: ['babel-preset-expo'],
  plugins: [
    // Temporarily disabled to allow bundling:
    // [
    //   'module-resolver',
    //   {
    //     root: ['./src'],
    //     extensions: ['.ios.js', '.android.js', '.js', '.ts', '.tsx', '.json'],
    //     alias: {
    //       '@nv/shared': '../packages/shared/src',
    //       '@': './src',
    //     },
    //   },
    // ],
    'react-native-reanimated/plugin',
  ],
};