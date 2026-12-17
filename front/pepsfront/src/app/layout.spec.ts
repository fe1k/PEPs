import { TestBed } from '@angular/core/testing';
import { BreakpointObserver } from '@angular/cdk/layout';
import { MOBILE_QUERY, startPage } from './layout';

describe('startPage', () => {
  function startPageFor(isPhone: boolean): string {
    const isMatched = jasmine.createSpy('isMatched').and.returnValue(isPhone);
    TestBed.configureTestingModule({
      providers: [{ provide: BreakpointObserver, useValue: { isMatched } }],
    });
    const page = TestBed.runInInjectionContext(startPage);
    expect(isMatched).toHaveBeenCalledWith(MOBILE_QUERY);
    return page;
  }

  it('should open the home page on a phone', () => {
    expect(startPageFor(true)).toBe('home');
  });

  it('should open the dashboard on larger screens', () => {
    expect(startPageFor(false)).toBe('dashboard');
  });
});
