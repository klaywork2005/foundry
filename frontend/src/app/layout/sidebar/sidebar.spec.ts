import { provideHttpClient } from '@angular/common/http';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { Sidebar } from './sidebar';

describe('Sidebar', () => {
  let component: Sidebar;
  let fixture: ComponentFixture<Sidebar>;

  beforeEach(async () => {
    await TestBed.configureTestingModule({
      imports: [Sidebar],
      providers: [provideRouter([]), provideHttpClient()],
    }).compileComponents();

    fixture = TestBed.createComponent(Sidebar);
    component = fixture.componentInstance;
    await fixture.whenStable();
  });

  it('should create', () => {
    expect(component).toBeTruthy();
  });

  it('displays the Foundry wordmark', () => {
    const root = fixture.nativeElement as HTMLElement;
    expect(root.querySelector('.wordmark')?.textContent).toContain('Foundry');
  });

  it('renders the main navigation', () => {
    const root = fixture.nativeElement as HTMLElement;
    expect(root.querySelector('nav[aria-label="Main"]')).not.toBeNull();
  });

  it('links to Orders', () => {
    const root = fixture.nativeElement as HTMLElement;
    expect(root.querySelector('nav a[href="/orders"]')?.textContent?.trim()).toBe('Orders');
  });

  it('links to Products', () => {
    const root = fixture.nativeElement as HTMLElement;
    expect(root.querySelector('nav a[href="/products"]')?.textContent?.trim()).toBe('Products');
  });

  it('renders a Sign out button', () => {
    const root = fixture.nativeElement as HTMLElement;
    expect(root.querySelector('button.sign-out')?.textContent?.trim()).toBe('Sign out');
  });

  it('toggles dark and light theme mode', () => {
    const root = fixture.nativeElement as HTMLElement;
    const toggle = root.querySelector<HTMLButtonElement>('button[aria-label*="mode"]')!;
    expect(toggle).toBeTruthy();
    const initial = document.documentElement.getAttribute('data-theme');
    toggle.click();
    expect(document.documentElement.getAttribute('data-theme')).not.toBe(initial);
  });
});
