import { TestBed } from '@angular/core/testing';
import { ThemeService } from './theme.service';

describe('ThemeService', () => {
  beforeEach(() => {
    localStorage.clear();
    document.documentElement.setAttribute('data-theme', 'light');
    TestBed.configureTestingModule({});
  });

  it('toggles between light and dark themes and persists to localStorage', () => {
    const service = TestBed.inject(ThemeService);
    expect(service.mode()).toBe('light');

    service.toggle();
    expect(service.mode()).toBe('dark');
    expect(document.documentElement.getAttribute('data-theme')).toBe('dark');
    expect(localStorage.getItem('foundry-theme')).toBe('dark');

    service.toggle();
    expect(service.mode()).toBe('light');
    expect(document.documentElement.getAttribute('data-theme')).toBe('light');
    expect(localStorage.getItem('foundry-theme')).toBe('light');
  });
});
