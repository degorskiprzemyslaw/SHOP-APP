import { ComponentFixture, TestBed } from '@angular/core/testing';
import { StatusBadge } from './status-badge';

describe('StatusBadge', () => {
  let fixture: ComponentFixture<StatusBadge>;

  beforeEach(async () => {
    await TestBed.configureTestingModule({
      imports: [StatusBadge],
    }).compileComponents();

    fixture = TestBed.createComponent(StatusBadge);
  });

  it.each([
    ['PENDING', 'Pending', 'pending'],
    ['CONFIRMED', 'Confirmed', 'confirmed'],
    ['REJECTED', 'Rejected', 'rejected'],
    ['CANCELLED', 'Cancelled', 'cancelled'],
  ] as const)('should show %s as %s', async (status, label, cssClass) => {
    // given
    fixture.componentRef.setInput('status', status);

    // when
    await fixture.whenStable();

    // then
    const badge = (fixture.nativeElement as HTMLElement).querySelector('.badge')!;
    expect(badge.textContent?.trim()).toBe(label);
    expect(badge.classList.contains(cssClass)).toBe(true);
  });
});
