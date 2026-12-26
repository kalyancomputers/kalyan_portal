import { TestBed } from '@angular/core/testing';
import { AreaPicker } from './area-picker';

describe('area picker', () => {
  it('includes everything under a ticked division', async () => {
    const fixture = TestBed.createComponent(AreaPicker);
    fixture.componentRef.setInput('divisions', [
      {
        id: 1,
        name: 'Anand',
        subDivisions: [{ id: 1, name: 'Borsad', talukas: [{ id: 1, name: 'Anklav' }] }],
      },
    ]);
    fixture.componentRef.setInput('selected', [{ level: 'TALUKA', id: 1 }]);
    await fixture.whenStable();
    const boxes = () =>
      Array.from<HTMLInputElement>(fixture.nativeElement.querySelectorAll('input'));
    expect(boxes().map((box) => box.checked)).toEqual([false, false, true]);

    boxes()[0].click();
    await fixture.whenStable();
    expect(boxes().map((box) => box.checked)).toEqual([true, true, true]);
    expect(boxes().map((box) => box.disabled)).toEqual([false, true, true]);
    expect(fixture.componentInstance.selected()).toEqual([{ level: 'DIVISION', id: 1 }]);
  });
});
