// @ts-check
/**
 * Configuration ESLint « flat config » du frontend BIBESTA.
 *
 * ⚠️ Depuis ESLint v9, le format `.eslintrc.json` est obsolète ; il a été
 * totalement supprimé dans ESLint v10. `angular-eslint` v22 ne supporte
 * d'ailleurs que le flat config. C'est donc ce fichier qui fait foi.
 */
const eslint = require('@eslint/js');
const tseslint = require('typescript-eslint');
const angular = require('angular-eslint');

module.exports = tseslint.config(
  {
    ignores: ['dist/**', 'node_modules/**', '.angular/**', 'projects/**/*'],
  },
  {
    files: ['**/*.ts'],
    extends: [
      eslint.configs.recommended,
      ...tseslint.configs.recommended,
      ...angular.configs.tsRecommended,
    ],
    processor: angular.processInlineTemplates,
    rules: {
      // Conventions de nommage Angular du projet.
      '@angular-eslint/component-selector': [
        'error',
        { type: 'element', prefix: 'app', style: 'kebab-case' },
      ],
      '@angular-eslint/directive-selector': [
        'error',
        { type: 'attribute', prefix: 'app', style: 'camelCase' },
      ],
      // Le projet contient encore quelques `any` historiques (dashboard,
      // statistiques). On les signale sans bloquer la CI pour l'instant.
      '@typescript-eslint/no-explicit-any': 'warn',
      // Les paramètres préfixés par `_` sont volontairement ignorés.
      '@typescript-eslint/no-unused-vars': [
        'error',
        { argsIgnorePattern: '^_', varsIgnorePattern: '^_' },
      ],
      // `interface X extends Y {}` est utilisé comme alias de type lisible.
      '@typescript-eslint/no-empty-object-type': 'off',
    },
  },
  {
    files: ['**/*.html'],
    extends: [
      ...angular.configs.templateRecommended,
      ...angular.configs.templateAccessibility,
    ],
    rules: {
      // Règles d'accessibilité conservées en avertissement : elles pointent
      // des améliorations réelles mais ne doivent pas bloquer le lint tant
      // que le design system n'est pas entièrement revu.
      '@angular-eslint/template/click-events-have-key-events': 'warn',
      '@angular-eslint/template/interactive-supports-focus': 'warn',
      // Migration *ngIf/*ngFor → @if/@for : amélioration progressive, non bloquante.
      '@angular-eslint/template/prefer-control-flow': 'warn',
      // Les <label> du design system sont associés visuellement via le layout ;
      // on signale sans bloquer tant que le markup n'est pas repris.
      '@angular-eslint/template/label-has-associated-control': 'warn',
    },
  }
);
