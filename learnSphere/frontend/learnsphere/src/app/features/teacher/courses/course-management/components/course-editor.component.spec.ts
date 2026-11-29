import { TestBed } from '@angular/core/testing';
import { SimpleChange } from '@angular/core';
import { CourseEditorComponent } from './course-editor.component';

/**
 * W8-14 (spec §11.3; BR-28): the course editor writes the overview fields — subtitle, level,
 * language, the three lists (one entry per line, ≤ 10 lines of ≤ 160 characters) and the preview
 * item picked from the course's own videos. Empty lines are dropped; "no preview" sends null.
 */
describe('CourseEditorComponent overview fields (W8-14)', () => {
  function setUp(course: Record<string, unknown>) {
    TestBed.configureTestingModule({ imports: [CourseEditorComponent] });
    const fixture = TestBed.createComponent(CourseEditorComponent);
    const component = fixture.componentInstance;
    component.course = course as never;
    component.previewOptions = [{ contentId: 71, title: 'Why shortest paths' }, { contentId: 72, title: 'Relaxation' }];
    component.ngOnChanges({ course: new SimpleChange(null, course, true) });
    fixture.detectChanges();
    return { fixture, component, el: fixture.nativeElement as HTMLElement };
  }

  const COURSE = {
    id: 5, title: 'Graph Algorithms', description: 'd', department: 'CS', thumbnail: '', price: 0, status: 'LIVE',
    subtitle: 'From BFS to Dijkstra', level: 'INTERMEDIATE', language: 'en',
    learningOutcomes: ['Implement Dijkstra'], requirements: [], targetAudience: ['Second-year students'], previewContentId: 71,
  };

  it('shows the overview fields and the course videos as preview options', () => {
    const { el, component } = setUp(COURSE);
    expect(component.form.value.subtitle).toBe('From BFS to Dijkstra');
    expect(component.form.value.learningOutcomes).toBe('Implement Dijkstra');
    expect(component.form.value.previewContentId).toBe(71);
    const options = Array.from(el.querySelectorAll('select[formControlName="previewContentId"] option')).map((o) => o.textContent?.trim());
    expect(options).toEqual(expect.arrayContaining(['Why shortest paths', 'Relaxation']));
  });

  it('emits the overview as lists and an explicit null preview', () => {
    const { component } = setUp(COURSE);
    const emitted: Record<string, unknown>[] = [];
    component.save.subscribe((p) => emitted.push(p as Record<string, unknown>));

    component.form.patchValue({ learningOutcomes: '  Implement Dijkstra \n\nProve the greedy choice', previewContentId: null });
    component.onSubmit();

    expect(emitted[0]).toMatchObject({
      subtitle: 'From BFS to Dijkstra', level: 'INTERMEDIATE', language: 'en',
      learningOutcomes: ['Implement Dijkstra', 'Prove the greedy choice'], requirements: [], targetAudience: ['Second-year students'],
      previewContentId: null,
    });
  });

  it('rejects more than ten entries or an entry over 160 characters', () => {
    const { component } = setUp(COURSE);
    const emitted: unknown[] = [];
    component.save.subscribe((p) => emitted.push(p));

    component.form.patchValue({ requirements: Array.from({ length: 11 }, (_, i) => `R${i}`).join('\n') });
    expect(component.form.invalid).toBe(true);
    component.onSubmit();

    component.form.patchValue({ requirements: 'x'.repeat(161) });
    expect(component.form.invalid).toBe(true);
    component.onSubmit();
    expect(emitted).toHaveLength(0);
  });
});
