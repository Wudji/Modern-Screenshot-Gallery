package top.wudji.modernscreenshotgallery.edit;

import java.awt.image.BufferedImage;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

public final class EditSession {
    public static final class State {
        private int[] adjustments;
        private ColorGrade.Preset preset;
        private final List<CanvasEdit> edits;
        private Watermark mark;

        private State() {
            preset(ColorGrade.Preset.ORIGINAL);
            edits = new ArrayList<>();
        }

        private State(State original) {
            adjustments = original.adjustments.clone();
            preset = original.preset;
            edits = new ArrayList<>(original.edits);
            mark = original.mark;
        }

        public ColorGrade.Preset preset() {
            return preset;
        }

        public void preset(ColorGrade.Preset value) {
            preset = value;
            adjustments = value.valuesCopy();
        }

        public int adjustment(int index) {
            return adjustments[index];
        }

        public void adjust(int index, int amount) {
            adjustments[index] = amount;
        }

        public void add(CanvasEdit edit) {
            edits.add(edit);
        }

        public void clearAnnotations() {
            edits.removeIf(CanvasEdit::annotation);
        }

        public Watermark mark() {
            return mark;
        }

        public void mark(Watermark value) {
            mark = value;
        }

        public BufferedImage render(BufferedImage source) {
            var result = ColorGrade.apply(source, adjustments);
            for (CanvasEdit edit : edits) {
                result = edit.apply(result);
            }
            return result;
        }
    }

    private final ArrayDeque<State> undo = new ArrayDeque<>();
    private final ArrayDeque<State> redo = new ArrayDeque<>();
    private State current = new State();

    public State state() {
        return current;
    }

    public void change(Consumer<State> edit, boolean group) {
        if (!group) {
            undo.push(current);
            if (undo.size() > 100) {
                undo.removeLast();
            }
        }
        redo.clear();
        current = new State(current);
        edit.accept(current);
    }

    public void reset() {
        undo.push(current);
        redo.clear();
        current = new State();
    }

    public void step(boolean forward) {
        var from = forward ? redo : undo;
        if (!from.isEmpty()) {
            (forward ? undo : redo).push(current);
            current = from.pop();
        }
    }
}
