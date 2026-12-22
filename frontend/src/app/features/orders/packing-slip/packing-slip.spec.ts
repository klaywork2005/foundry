import { provideRouter } from '@angular/router';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { PackingSlip } from './packing-slip';

describe('PackingSlip', () => {
  let component: PackingSlip;
  let fixture: ComponentFixture<PackingSlip>;

  beforeEach(async () => {
    await TestBed.configureTestingModule({
      providers: [provideRouter([])],
      imports: [PackingSlip],
    }).compileComponents();

    fixture = TestBed.createComponent(PackingSlip);
    component = fixture.componentInstance;
    await fixture.whenStable();
  });

  it('should create', () => {
    expect(component).toBeTruthy();
  });
});
