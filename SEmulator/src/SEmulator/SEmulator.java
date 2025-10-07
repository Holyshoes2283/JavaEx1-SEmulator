package SEmulator;
import java.util.*;


public class SEmulator {



    public static State execute(List<Instruction> program) {
        State st = new State();
        st.vars.putIfAbsent("y", 0);

        // ---------- Pass 1: label resolution ----------
        for (int i = 0; i < program.size(); i++) {
            Instruction instr = program.get(i);
            if (instr.label != null && !instr.label.isBlank()) {
                st.labels.put(instr.label.toUpperCase(), i);
            }
        }

        // ---------- Pass 2: program execution ----------
        int pc = 0;
        while (pc >= 0 && pc < program.size()) {
            Instruction instr = program.get(pc);
            String[] parts = instr.command.trim().split("\\s+");
            if (parts.length == 0) {
                pc++;
                continue;
            }

            String op = parts[0].toUpperCase();

            switch (op) {
                case "INCREASE": {
                    String var = parts[1];
                    st.vars.put(var, st.vars.getOrDefault(var, 0) + 1);
                    st.cycles += 1;
                    pc++;
                    break;
                }
                case "DECREASE": {
                    String var = parts[1];
                    st.vars.put(var, st.vars.getOrDefault(var, 0) - 1);
                    st.cycles += 1;
                    pc++;
                    break;
                }
                case "JUMP_NOT_ZERO": {
                    String var = parts[1];
                    String label = parts[2];
                    if (st.vars.getOrDefault(var, 0) != 0) {
                        Integer tgt = st.labels.get(label.toUpperCase());
                        if (tgt != null) {
                            pc = tgt;
                            st.cycles += 2;
                            break;
                        }
                    }
                    st.cycles += 2;
                    pc++;
                    break;
                }
                case "NEUTRAL": {
                    st.cycles += 0;
                    pc++;
                    break;
                }
                case "ZERO_VARIABLE": {
                    String var = parts[1];
                    st.vars.put(var, 0);
                    st.cycles += 1;
                    pc++;
                    break;
                }
                case "GOTO_LABEL": {
                    String label = parts[1];
                    Integer tgt = st.labels.get(label.toUpperCase());
                    if (tgt != null) {
                        pc = tgt;
                    } else {
                        pc++;
                    }
                    st.cycles += 1;
                    break;
                }
                case "ASSIGNMENT": {
                    String target = parts[1];
                    String source = parts[2];
                    int val = st.vars.getOrDefault(source, 0);
                    st.vars.put(target, val);
                    st.cycles += 4;
                    pc++;
                    break;
                }
                case "CONSTANT_ASSIGNMENT": {
                    String target = parts[1];
                    int constant = Integer.parseInt(parts[2]);
                    st.vars.put(target, constant);
                    st.cycles += 2;
                    pc++;
                    break;
                }
                case "JUMP_ZERO": {
                    String var = parts[1];
                    String label = parts[2];
                    if (st.vars.getOrDefault(var, 0) == 0) {
                        Integer tgt = st.labels.get(label.toUpperCase());
                        if (tgt != null) {
                            pc = tgt;
                            st.cycles += 2;
                            break;
                        }
                    }
                    st.cycles += 2;
                    pc++;
                    break;
                }
                case "JUMP_EQUAL_CONSTANT": {
                    String var = parts[1];
                    int constant = Integer.parseInt(parts[2]);
                    String label = parts[3];
                    if (st.vars.getOrDefault(var, 0) == constant) {
                        Integer tgt = st.labels.get(label.toUpperCase());
                        if (tgt != null) {
                            pc = tgt;
                            st.cycles += 2;
                            break;
                        }
                    }
                    st.cycles += 2;
                    pc++;
                    break;
                }
                case "JUMP_EQUAL_VARIABLE": {
                    String v1 = parts[1];
                    String v2 = parts[2];
                    String label = parts[3];
                    if (Objects.equals(st.vars.getOrDefault(v1, 0),
                            st.vars.getOrDefault(v2, 0))) {
                        Integer tgt = st.labels.get(label.toUpperCase());
                        if (tgt != null) {
                            pc = tgt;
                            st.cycles += 2;
                            break;
                        }
                    }
                    st.cycles += 2;
                    pc++;
                    break;
                }

                // 🆕 NEW: VARIABLE_COMPARISON (from section 5)
                case "VARIABLE_COMPARISON": {
                    // Format: VARIABLE_COMPARISON var1 var2 label
                    if (parts.length < 4) {
                        System.out.println("Error: VARIABLE_COMPARISON requires 3 parameters (var1 var2 label)");
                        pc++;
                        break;
                    }

                    String var1 = parts[1];
                    String var2 = parts[2];
                    String label = parts[3];

                    int val1 = st.vars.getOrDefault(var1, 0);
                    int val2 = st.vars.getOrDefault(var2, 0);

                    if (val1 == val2) {
                        Integer tgt = st.labels.get(label.toUpperCase());
                        if (tgt != null) {
                            pc = tgt;
                        } else {
                            System.out.println("Warning: Undefined label '" + label + "'");
                            pc++;
                        }
                    } else {
                        pc++;
                    }

                    st.cycles += 2;
                    break;
                }

                case "EXIT": {
                    st.yVal++;
                    st.vars.put("y", st.yVal);
                    return st;
                }

                default: {
                    System.out.println("Unknown command: " + op + " (original: " + instr.command + ")");
                    pc++;
                    break;
                }
            }

            // 🧮 After every instruction — update y counter
            st.yVal++;
            st.vars.put("y", st.yVal);
        }

        return st;
    }
}
