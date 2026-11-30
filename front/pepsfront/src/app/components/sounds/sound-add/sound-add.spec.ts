import { ComponentFixture, TestBed } from '@angular/core/testing';
import { of, throwError } from 'rxjs';
import { provideNoopAnimations } from '@angular/platform-browser/animations';
import { SoundAddComponent } from './sound-add';
import { ApiService } from '../../../services/api';

describe('SoundAddComponent', () => {
  let component: SoundAddComponent;
  let fixture: ComponentFixture<SoundAddComponent>;
  let api: jasmine.SpyObj<ApiService>;

  beforeEach(async () => {
    api = jasmine.createSpyObj<ApiService>('ApiService', ['uploadSound']);
    api.uploadSound.and.returnValue(of({} as any));
    await TestBed.configureTestingModule({
      imports: [SoundAddComponent],
      providers: [{ provide: ApiService, useValue: api }, provideNoopAnimations()],
    }).compileComponents();
    fixture = TestBed.createComponent(SoundAddComponent);
    component = fixture.componentInstance;
    fixture.detectChanges();
  });

  function selectFile(name: string) {
    const file = new File(['abc'], name);
    component.onFileSelected({ target: { files: [file] } } as unknown as Event);
    return file;
  }

  it('should reject unsupported extensions', () => {
    selectFile('notes.txt');
    expect(component.uploadError()).toContain('Format non supporté');
    expect(component.newSound().file).toBeNull();
  });

  it('should require name, type and file', () => {
    component.uploadSound();
    expect(component.uploadError()).toBe('Nom obligatoire');
    component.updateSoundName('Cri');
    component.uploadSound();
    expect(component.uploadError()).toBe('Type obligatoire');
    component.updateSoundType('Vocal');
    component.uploadSound();
    expect(component.uploadError()).toBe('Fichier obligatoire');
    expect(api.uploadSound).not.toHaveBeenCalled();
  });

  it('should send file, name, soundType and durationSeconds', () => {
    const file = selectFile('cri.mp3');
    component.newSound.update(s => ({ ...s, durationSeconds: 12 }));
    component.updateSoundName(' Cri ');
    component.updateSoundType('Vocal');
    spyOn(component.soundAdded, 'emit');

    component.uploadSound();

    const formData = api.uploadSound.calls.mostRecent().args[0];
    expect(formData.get('file')).toEqual(file);
    expect(formData.get('name')).toBe('Cri');
    expect(formData.get('soundType')).toBe('Vocal');
    expect(formData.get('durationSeconds')).toBe('12');
    expect(component.soundAdded.emit).toHaveBeenCalled();
  });

  it('should show the backend error message', () => {
    api.uploadSound.and.returnValue(throwError(() => ({ error: { message: 'Too large' } })));
    selectFile('cri.mp3');
    component.updateSoundName('Cri');
    component.updateSoundType('Vocal');
    component.uploadSound();
    expect(component.uploadError()).toBe('Too large');
    expect(component.isUploading()).toBeFalse();
  });

  it('should emit cancel', () => {
    spyOn(component.cancel, 'emit');
    component.onCancel();
    expect(component.cancel.emit).toHaveBeenCalled();
  });
});
