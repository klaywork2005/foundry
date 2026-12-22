import { provideRouter } from '@angular/router';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { PrintPlan } from './print-plan';

describe('PrintPlan', () => {
  let component: PrintPlan;
  let fixture: ComponentFixture<PrintPlan>;

  beforeEach(async () => {
    await TestBed.configureTestingModule({
      providers: [provideRouter([])],
      imports: [PrintPlan],
    }).compileComponents();

    fixture = TestBed.createComponent(PrintPlan);
    component = fixture.componentInstance;
    await fixture.whenStable();
  });

  it('should create', () => {
    expect(component).toBeTruthy();
  });
});
