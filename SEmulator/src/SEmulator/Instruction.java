package SEmulator;

public class Instruction {
    public int number;       // instruction number
    public String type;      // "B" or "S"
    public String label;     // label name or empty
    public String command;   // the actual command
    public int cycles;       // cycles used


    public Instruction(int number, String type, String label, String command, int cycles) {
        this.number = number;
        this.type = type;
        this.label = label;
        this.command = command;
        this.cycles = cycles;
    }

    @Override
    public String toString() {
        return "#" + number + " (" + type + ") [" + (label.isBlank() ? "     " : label) + "] "
                + command + " (" + cycles + ")";
    }
}

