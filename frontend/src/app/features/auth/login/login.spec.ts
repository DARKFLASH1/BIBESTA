import { TestBed } from '@angular/core/testing';
import { describe, it, expect } from 'vitest';
import { LoginComponent } from './login';

describe('LoginComponent (P3.7 — spec minimal vitest, ne teste que onLogin sans réseau)', () => {
  it('ne soumet pas quand un champ est vide', () => {
    const fixture = TestBed.createComponent(LoginComponent);
    const c = fixture.componentInstance;
    c.credentials = { identifiant: '', motDePasse: 'x' };
    c.onLogin();
    expect(c.erreur()).toContain('remplir');
  });
});
