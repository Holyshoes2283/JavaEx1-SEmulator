package SEmulator;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class State {
    public Map<String, Integer> vars = new HashMap<>();   // variables
    public Map<String, Integer> labels = new HashMap<>(); // label -> instruction index
    public List<String> inputs = new ArrayList<>();       // inputs entered
    public int cycles = 0;                                // cycles executed
    public int yVal = 0;                                  // count of executed instructions
}