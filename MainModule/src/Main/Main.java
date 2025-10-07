package Main;

import java.util.*;
import java.io.*;

import SEmulator.SEmulator;
import SEmulator.Instruction;
import SEmulator.State;






public class Main {
    static class RunStats {
        int runNumber;
        int runLevel;
        List<String> inputs;
        int yValue;
        int cycles;

        RunStats(int runNumber, int runLevel, List<String> inputs, int yValue, int cycles) {
            this.runNumber = runNumber;
            this.runLevel = runLevel;
            this.inputs = new ArrayList<>(inputs);
            this.yValue = yValue;
            this.cycles = cycles;
        }

        @Override
        public String toString() {
            return String.format(
                    "Run #%d | Level: %d | Inputs: %s | y: %d | Cycles: %d",
                    runNumber, runLevel, inputs, yValue, cycles
            );
        }
    }



    private static List<RunStats> runHistory = new ArrayList<>();
    private static List<Instruction> loadedProgram = new ArrayList<>();
    private static int runNumber = 0;
    private static int runLevel = 0;
    private static List<String> inputs = new ArrayList<>();
    private static int yValue = 0;
    private static int cycles = 0;
    private static String programName = "UnknownProgram";
    private static List<Instruction> programInstructions = new ArrayList<>();

    public static void main(String[] args) {
        Scanner sc = new Scanner(System.in);
        boolean running = true;


        while (running) {
            System.out.println("\n=== MENU ===");
            System.out.println("1. Display system details from XML");
            System.out.println("2. Display program currently loaded");
            System.out.println("3. Expand a command from loaded program");
            System.out.println("4. Run loaded program");
            System.out.println("5. Display statistics");
            System.out.println("6. Exit");
            System.out.print("Enter choice: ");

            String choice = sc.nextLine();

            switch (choice) {
                case "1":
                    displaySystemDetails();
                    break;
                case "2":
                    displayLoadedProgram();
                    break;

                case "3":
                    if (programInstructions.isEmpty()) {
                        System.out.println("No program loaded.");
                        break;
                    }
                    int maxDegree = computeProgramDegree(programInstructions);
                    System.out.println("Program maximum degree = " + maxDegree);
                    expandCommand(sc); // this will ask user how much to expand
                    break;

                case "4":
                    runProgram();
                    break;
                case "5":
                    displayStatistics();
                    break;
                case "6":
                    running = false;
                    break;
                default:
                    System.out.println("Invalid choice, try again.");
            }
        }
        sc.close();
        System.out.println("Exiting console...");
    }

    // ------------ MENU IMPLEMENTATIONS ------------

    private static void displaySystemDetails() {
        Scanner sc = new Scanner(System.in);
        System.out.print("Enter full path to XML file: ");
        String path = sc.nextLine().trim();

        File xmlFile = new File(path);

        // --- Validation checks ---
        if (!xmlFile.isAbsolute()) {
            System.out.println("Error: Please provide a full absolute path (not relative).");
            return;
        }
        if (!xmlFile.exists()) {
            System.out.println("Error: File not found at " + path);
            return;
        }
        if (!path.toLowerCase().endsWith(".xml")) {
            System.out.println("Error: File must have .xml extension.");
            return;
        }

        try {
            javax.xml.parsers.DocumentBuilderFactory dbf = javax.xml.parsers.DocumentBuilderFactory.newInstance();
            javax.xml.parsers.DocumentBuilder db = dbf.newDocumentBuilder();
            org.w3c.dom.Document doc = db.parse(xmlFile);
            doc.getDocumentElement().normalize();

            // Program name
            String loadedProgramName = doc.getDocumentElement().getAttribute("name");
            if (loadedProgramName == null || loadedProgramName.isBlank()) {
                System.out.println("Error: Program name missing in XML.");
                return;
            }

            org.w3c.dom.NodeList instrNodes = doc.getElementsByTagName("S-Instruction");

            // --- PASS 1: Collect all labels before building instructions ---
            Set<String> labelsSeen = new HashSet<>();
            for (int i = 0; i < instrNodes.getLength(); i++) {
                org.w3c.dom.Element e = (org.w3c.dom.Element) instrNodes.item(i);
                org.w3c.dom.NodeList lbls = e.getElementsByTagName("S-Label");
                if (lbls.getLength() > 0) {
                    String label = lbls.item(0).getTextContent().trim().toUpperCase();
                    if (!label.isEmpty()) {
                        labelsSeen.add(label);
                    }
                }
            }

            // --- PASS 2: Build instruction objects ---
            List<Instruction> newInstructions = new ArrayList<>();
            int lineNum = 1;

            for (int i = 0; i < instrNodes.getLength(); i++) {
                org.w3c.dom.Element e = (org.w3c.dom.Element) instrNodes.item(i);

                String type = e.getAttribute("type").equalsIgnoreCase("synthetic") ? "S" : "B";
                String name = e.getAttribute("name");
                String label = "";

                // Optional label on this instruction
                org.w3c.dom.NodeList lbls = e.getElementsByTagName("S-Label");
                if (lbls.getLength() > 0) {
                    label = lbls.item(0).getTextContent().trim().toUpperCase();
                }

                StringBuilder command = new StringBuilder(name);

                // Variable (optional)
                org.w3c.dom.NodeList vars = e.getElementsByTagName("S-Variable");
                if (vars.getLength() > 0) {
                    String var = vars.item(0).getTextContent().trim();
                    command.append(" ").append(var);
                }

                // Arguments (optional)
                org.w3c.dom.NodeList args = e.getElementsByTagName("S-Instruction-Argument");

                // Special reordering for JUMP_EQUAL_CONSTANT
                if (name.equalsIgnoreCase("JUMP_EQUAL_CONSTANT")) {
                    String constVal = "";
                    String labelVal = "";
                    for (int j = 0; j < args.getLength(); j++) {
                        org.w3c.dom.Element arg = (org.w3c.dom.Element) args.item(j);
                        String argName = arg.getAttribute("name");
                        String value = arg.getAttribute("value").trim();
                        if (argName.equalsIgnoreCase("constantValue")) constVal = value;
                        if (argName.equalsIgnoreCase("JEConstantLabel")) labelVal = value;
                    }
                    command.append(" ").append(constVal).append(" ").append(labelVal);
                } else {
                    for (int j = 0; j < args.getLength(); j++) {
                        org.w3c.dom.Element arg = (org.w3c.dom.Element) args.item(j);
                        String value = arg.getAttribute("value").trim();
                        command.append(" ").append(value);
                    }
                }

                // Build final uppercase command string
                String cmd = command.toString().toUpperCase();
                int cycles = lookupCycles(name);

                Instruction instr = new Instruction(lineNum, type, label, cmd, cycles);
                newInstructions.add(instr);
                lineNum++;
            }

            // --- PASS 3: Validate label usage (only warn, don’t stop) ---
            for (Instruction instr : newInstructions) {
                String[] parts = instr.command.split("\\s+");
                if (parts.length > 1) {
                    String last = parts[parts.length - 1];
                    // If last token looks like a label (starts with 'L' or EXIT)
                    if (last.matches("L\\d+") || last.equalsIgnoreCase("EXIT")) {
                        if (!labelsSeen.contains(last) && !last.equalsIgnoreCase("EXIT")) {
                            System.out.println("⚠ Warning: Instruction references undefined label '" + last + "'");
                        }
                    }
                }
            }

            // If everything loaded fine
            programInstructions = newInstructions;
            programName = loadedProgramName;

            System.out.println("XML file is valid. Program '" + programName +
                    "' loaded successfully with " + programInstructions.size() + " instructions.");

        } catch (Exception e) {
            System.out.println("Error: Could not parse XML file. Details: " + e.getMessage());
        }
    }







    private static void displayLoadedProgram() {
        if (programInstructions.isEmpty()) {
            System.out.println("No program loaded.");
            return;
        }

        System.out.println("Program name: " + programName);

        // ---- Collect inputs (xi) ----
        LinkedHashSet<String> inputsSet = new LinkedHashSet<>();
        for (Instruction instr : programInstructions) {

            if (instr.command.contains("x")) {
                for (String token : instr.command.split("\\s+")) {
                    if (token.matches("x\\d+")) {
                        inputsSet.add(token.toUpperCase());
                    }
                }
            }
        }
        System.out.println("Inputs used: " + inputsSet);

        // ---- Collect labels ----
        LinkedHashSet<String> labels = new LinkedHashSet<>();
        boolean hasExit = false;
        for (Instruction instr : programInstructions) {
            if (instr.label != null && !instr.label.isBlank()) {
                if (instr.label.equalsIgnoreCase("EXIT")) {
                    hasExit = true;
                } else {
                    labels.add(instr.label);
                }
            }
        }
        if (hasExit) labels.add("EXIT");
        System.out.println("Labels used: " + labels);

        // ---- Print program instructions ----
        System.out.println("\nInstructions:");
        for (Instruction instr : programInstructions) {
            instr.command = instr.command.toUpperCase();
            String labelField = (instr.label == null || instr.label.isBlank())
                    ? "[     ]"
                    : String.format("[%-5s]", instr.label);  // רווחים עד 5 תווים
            // System.out.println("\nCommand: " + instr.command);
            System.out.printf("#%d (%s) %s %s (%d)\n",
                    instr.number,
                    instr.type,
                    labelField,
                    instr.command.toUpperCase()
                    ,
                    instr.cycles
            );
        }
    }

    static class ExpandedInstruction {
        Instruction instr;
        ExpandedInstruction parent;
        ExpandedInstruction(Instruction instr, ExpandedInstruction parent) {
            this.instr = instr;
            this.parent = parent;
        }
    }

    private static int computeDegree(Instruction instr) {
        System.out.println("type is: "+instr.type);
        if (instr.type.equals("synthetic")) return 1;
        if (instr.type.equals("B")) return 0;
        if (instr.type.equals("S")) return 1; // placeholder
        return 0;
    }
    private static int computeProgramDegree(List<Instruction> program) {
        int maxDegree = 0;
        for (Instruction instr : program) {
            int d = computeDegree(instr);
            System.out.println("d is: "+d);
            if (d > maxDegree) maxDegree = d;
        }
        return maxDegree;
    }
    private static List<ExpandedInstruction> expandProgram(List<Instruction> original, int degree) {
        List<ExpandedInstruction> result = new ArrayList<>();
        for (Instruction instr : original) {
            // If it's basic or degree = 0, just copy
            if (instr.type.equals("B") || degree == 0) {
                result.add(new ExpandedInstruction(instr, null));
            } else {
                // Stub: simulate expansion
                // In reality, look up expansion rules for instr.command
                Instruction fake = new Instruction(
                        instr.number * 10, "B", "", instr.command + " (expanded)", 1
                );
                result.add(new ExpandedInstruction(fake, new ExpandedInstruction(instr, null)));
            }
        }
        return result;
    }
    private static void expandCommand(Scanner sc) {
        if (programInstructions == null || programInstructions.isEmpty()) {
            System.out.println("No program loaded. Please load a valid XML file first.");
            return;
        }

        // 1. compute max degree (synthetic depth)
        int maxDegree = 0;
        for (Instruction instr : programInstructions) {
            int deg = computeDegree(instr);
            if (deg > maxDegree) maxDegree = deg;
        }

        System.out.println("Maximum degree of this program = " + maxDegree);
        int chosenDegree = -1;
        while (chosenDegree < 0 || chosenDegree > maxDegree) {
            System.out.print("Enter degree to expand (0.." + maxDegree + "): ");
            try {
                chosenDegree = Integer.parseInt(sc.nextLine().trim());
                if (chosenDegree < 0 || chosenDegree > maxDegree) {
                    System.out.println("Invalid input, must be between 0 and " + maxDegree);
                }
            } catch (NumberFormatException e) {
                System.out.println("Please enter a number.");
            }
        }

        // 2. Expand program
        List<ExpandedInstruction> expanded = expandProgram(programInstructions, chosenDegree);

        // 3. Print expanded program with lineage
        for (ExpandedInstruction ei : expanded) {
            String labelField = (ei.instr.label == null || ei.instr.label.isBlank())
                    ? "[     ]"
                    : String.format("[%-5s]", ei.instr.label);

            System.out.printf("#%d (%s) %s %s (%d)",
                    ei.instr.number,
                    ei.instr.type,
                    labelField,
                    ei.instr.command,
                    ei.instr.cycles);

            // lineage chain
            ExpandedInstruction parent = ei.parent;
            while (parent != null) {
                Instruction pi = parent.instr;
                String parentLabelField = (pi.label == null || pi.label.isBlank())
                        ? "[     ]"
                        : String.format("[%-5s]", pi.label);

                System.out.printf("  >>>  #%d (%s) %s %s (%d)",
                        pi.number,
                        pi.type,
                        parentLabelField,
                        pi.command,
                        pi.cycles);

                parent = parent.parent;
            }
            System.out.println();
        }
    }
    private static void runProgram() {
        if (programInstructions.isEmpty()) {
            System.out.println("No program loaded.");
            return;
        }
        runNumber++;
        runLevel++;
        System.out.println("Running program...");

        // Here we hand over execution to SEmulator
        State result = SEmulator.execute(programInstructions);
        System.out.println("Program size:"+ programInstructions.size());
        System.out.println("result State cycles:"+ result.cycles);
        // Collect results from SEmulator
        yValue = result.vars.getOrDefault("y", 0);
        cycles = result.cycles;
        inputs = result.inputs;

        System.out.println("Program finished. y=" + yValue + " cycles=" + cycles);
        // Save this run in the history
        RunStats stats = new RunStats(runNumber, runLevel, inputs, yValue, cycles);
        runHistory.add(stats);

    }
    private static void displayStatistics() {
        System.out.println("Run number: " + runNumber);
        System.out.println("Run level: " + runLevel);
        System.out.println("Inputs: " + inputs);
        System.out.println("Final y value: " + yValue);
        System.out.println("Cycles used: " + cycles);
    }
    private static void loadProgramFromFile(String filename) {
        programInstructions.clear();

        try (Scanner fileScanner = new Scanner(new java.io.File(filename))) {
            int lineNum = 1;
            while (fileScanner.hasNextLine()) {
                String line = fileScanner.nextLine().trim();
                if (line.isEmpty() || line.startsWith("#")) {
                    continue; // skip empty or comment lines
                }

                String type = "B";   // default: Basic instruction
                String label = "";
                String command = line;
                int cycles = 1;      // default cycles

                // Handle "LABEL: command" format
                if (line.contains(":")) {
                    String[] parts = line.split(":", 2);
                    label = parts[0].trim();
                    command = parts[1].trim();
                }

                // If the whole line is EXIT, treat it specially
                if (command.equalsIgnoreCase("EXIT")) {
                    label = "EXIT";
                }

                // Create a new Instruction for this line
                Instruction instr = new Instruction(lineNum, type, label, command, cycles);
                programInstructions.add(instr);

                lineNum++;
            }

            System.out.println("Program loaded successfully with " + programInstructions.size() + " instructions.");
        } catch (Exception e) {
            System.out.println("Error loading program file: " + e.getMessage());
        }
    }

    private static int lookupCycles(String name) {
        if (name == null) return 1;
        switch (name.toUpperCase()) {
            case "INCREASE": return 1;
            case "DECREASE": return 1;
            case "JUMP_NOT_ZERO": return 2;
            case "NEUTRAL": return 0;
            case "ZERO_VARIABLE": return 1;
            case "GOTO_LABEL": return 1;
            case "ASSIGNMENT": return 4;
            case "CONSTANT_ASSIGNMENT": return 2;
            case "JUMP_ZERO": return 2;
            case "JUMP_EQUAL_CONSTANT": return 2;
            case "JUMP_EQUAL_VARIABLE": return 2;
            case "VARIABLE_COMPARISON": return 2;
            case "EXIT": return 0;
            default: return 1;
        }
    }

}
