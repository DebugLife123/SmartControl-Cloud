import js from '@eslint/js';
import globals from 'globals';
import vue from 'eslint-plugin-vue';

export default [
  { ignores: ['dist/**','node_modules/**'] },
  js.configs.recommended,
  ...vue.configs['flat/essential'],
  { files: ['src/**/*.{js,vue}'], languageOptions: { globals: globals.browser },
    rules: { 'vue/multi-word-component-names': 'off', 'no-irregular-whitespace': ['error', {skipStrings:true,skipTemplates:true}] } },
];
