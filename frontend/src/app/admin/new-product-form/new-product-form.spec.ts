import { ComponentFixture, TestBed } from '@angular/core/testing';
import { NewProductForm } from './new-product-form';
import { provideHttpClient } from '@angular/common/http';
import { provideHttpClientTesting } from '@angular/common/http/testing';

describe('NewProductForm', () => {
  let component: NewProductForm;
  let fixture: ComponentFixture<NewProductForm>;

  beforeEach(async () => {
    await TestBed.configureTestingModule({
      imports: [NewProductForm],
      providers: [provideHttpClient(), provideHttpClientTesting()],
    }).compileComponents();

    fixture = TestBed.createComponent(NewProductForm);
    component = fixture.componentInstance;
    await fixture.whenStable();
  });

  it('should create', () => {
    expect(component).toBeTruthy();
  });
});
