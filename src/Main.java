// Qery is a single file build as i can only bundle a single file into a jar and exe [i use Launch4j with .jar]
import java.awt.datatransfer.DataFlavor;
import java.util.List;
import java.util.Properties;
import javax.swing.*;
import javax.swing.undo.*;
import javax.swing.event.*;
import javax.swing.text.*;
import java.awt.*;
import java.util.ArrayList;
import java.time.*;
import java.io.*;
import java.nio.file.*;
import java.awt.event.ActionEvent;

class QeryEditor extends JTextPane {

    private boolean formatting = false;

    public QeryEditor() {
        addCaretListener(e -> {
            if (!formatting) {
                SwingUtilities.invokeLater(this::formatText);
            }
        });
    }

    public boolean isformatting() {
        return formatting;
    }

    public void formatText() {
        if (formatting) return;

        formatting = true;

        try {
            StyledDocument doc = getStyledDocument();
            String content = getText();

            SimpleAttributeSet normal = new SimpleAttributeSet();
            StyleConstants.setFontFamily(normal, getFont().getFamily());
            StyleConstants.setFontSize(normal, getFont().getSize());
            StyleConstants.setForeground(normal, getForeground());

            doc.setCharacterAttributes(0, doc.getLength(), normal, true);

            for (int i = 1; i <= 6; i++) {
                int size = switch (i) {
                    case 1 -> 28;
                    case 2 -> 24;
                    case 3 -> 21;
                    case 4 -> 18;
                    case 5 -> 16;
                    default -> 14;
                };

                applyStyle("<h" + i + ">", "</h" + i + ">", size, true, false, false, false);
            }

            applyStyle("<b>", "</b>", 0, true, false, false, false);
            applyStyle("<i>", "</i>", 0, false, true, false, false);
            applyStyle("<s>", "</s>", 0, false, false, true, false);
            applyStyle("<u>", "</u>", 0, false, false, false, true);

        } finally {
            formatting = false;
        }
    }

    private void applyStyle(
            String opening,
            String closing,
            int fontSize,
            boolean bold,
            boolean italic,
            boolean strike,
            boolean underline) {

        StyledDocument doc = getStyledDocument();
        String content = getText();

        int position = 0;

        while ((position = content.indexOf(opening, position)) != -1) {

            int start = position + opening.length();
            int end = content.indexOf(closing, start);

            if (end == -1) break;

            SimpleAttributeSet style = new SimpleAttributeSet();

            if (fontSize > 0) {
                StyleConstants.setFontSize(style, fontSize);
            }

            if (bold) StyleConstants.setBold(style, true);
            if (italic) StyleConstants.setItalic(style, true);
            if (strike) StyleConstants.setStrikeThrough(style, true);
            if (underline) StyleConstants.setUnderline(style, true);

            if (end > start) {
                doc.setCharacterAttributes(start, end - start, style, false);
            }

            boolean caretInside = getCaretPosition() >= start && getCaretPosition() <= end;

            SimpleAttributeSet tagStyle = new SimpleAttributeSet();

            if (!caretInside) {
                StyleConstants.setForeground(tagStyle, getBackground());
                StyleConstants.setFontSize(tagStyle, 1);
            } 
            else {
                StyleConstants.setForeground(tagStyle, getForeground());
                StyleConstants.setFontSize(tagStyle, getFont().getSize());
            }

            doc.setCharacterAttributes(position, opening.length(), tagStyle, true);
            doc.setCharacterAttributes(end, closing.length(), tagStyle, true);

            position = end + closing.length();
        }
    }

    public int getLineOfOffset(int offset) {
        return getDocument().getDefaultRootElement().getElementIndex(offset);
    }

    public int getLineStartOffset(int line) throws BadLocationException {
        return getDocument().getDefaultRootElement().getElement(line).getStartOffset();
    }

    public int getLineEndOffset(int line) throws BadLocationException {
        return Math.min(getDocument().getDefaultRootElement().getElement(line).getEndOffset(),getDocument().getLength());
    }

    public int getLineCount() {
        return getDocument().getDefaultRootElement().getElementCount();
    }

    public void insert(String str, int position) {
        try {
            getDocument().insertString(position, str, null);
        } catch (BadLocationException e) {
            e.printStackTrace();
        }
    }

    public void replaceRange(String str, int start, int end) {
        try {
            getDocument().remove(start, end - start);
            getDocument().insertString(start, str, null);
        } catch (BadLocationException e) {
            e.printStackTrace();
        }
    }

    public void setLineWrap(boolean wrap) {
        putClientProperty("lineWrap", wrap);
    }

    public void setWrapStyleWord(boolean wrap) {
        putClientProperty("wrapStyleWord", wrap);
    }
}

public class Main {
    static File currentFile;
    static QeryEditor text = new QeryEditor();
    // adding logo 
    static int defaultFontSize = text.getFont().getSize();
    static boolean changed = false;
    static UndoManager undoManager = new UndoManager();
    static JTextField findField = new JTextField(18);
    static JTextField replaceField = new JTextField(18);
    static JCheckBox matchCase = new JCheckBox("Match Case");
    static JLabel matchCount = new JLabel("0 of 0");
    static ArrayList<Integer> matches = new ArrayList<>();
    static ArrayList<Object> normalHighlights = new ArrayList<>();
    static ArrayList<File> recentFiles = new ArrayList<>();
    static JLabel wordCount = new JLabel("Words: 0");
    static JLabel hackatimeTime = new JLabel("Hackatime: Start Coding gng!");
    static Object currentHighlight;
    static int indentSize = 4;
    static final Properties settings = new Properties();
    static boolean darkMode = true;
    static final File settingsFile = new File(System.getProperty("user.home"), ".qery.properties");
    static Highlighter.HighlightPainter normalPainter = new DefaultHighlighter.DefaultHighlightPainter(Color.YELLOW);
    static Highlighter.HighlightPainter selectedPainter = new DefaultHighlighter.DefaultHighlightPainter(Color.ORANGE);

    public static void main(String args[]) {
        // Menu and all
        JFrame frame = new JFrame("Qery");
        ImageIcon icon = new ImageIcon("./assets/Qery_logo.png");
        frame.setIconImage(icon.getImage());
        text.setSelectionColor(Color.ORANGE);
        enableAutoClose();
        JMenuBar bar = new JMenuBar();
        JMenu file = new JMenu("File");
        JMenu recentMenu = new JMenu("Open Recent");
        JMenu edit = new JMenu("Edit");
        JMenu view = new JMenu("View");
        JMenuItem increaseFont = new JMenuItem("Font Size +");
        JMenuItem decreaseFont = new JMenuItem("Font Size -");
        JMenuItem resetFont = new JMenuItem("Reset Font Size");
        int[] fontSize = {defaultFontSize};
        JMenuItem newFile = new JMenuItem("New");
        JMenuItem openFile = new JMenuItem("Open");
        JMenuItem saveFile = new JMenuItem("Save");
        JMenuItem saveAs = new JMenuItem("Save As");
        JMenuItem exit = new JMenuItem("Exit");
        JMenuItem undo = new JMenuItem("Undo");
        JMenuItem redo = new JMenuItem("Redo");
        JMenuItem cut = new JMenuItem("Cut");
        JMenuItem copy = new JMenuItem("Copy");
        JMenuItem paste = new JMenuItem("Paste");
        JMenuItem selectAll = new JMenuItem("Select All");
        JMenuItem find = new JMenuItem("Find");
        JMenuItem replace = new JMenuItem("Replace");
        JMenuItem print = new JMenuItem("Print");
        JMenuItem setIndentSize = new JMenuItem("Indent Size");
        JMenuItem goToLine = new JMenuItem("Go to Line");
        JMenu extensions = new JMenu("Extensions");
        JMenuItem hackatimeSetup = new JMenuItem("Hackatime Settings");

        JPanel searchPanel = new JPanel(new FlowLayout(FlowLayout.LEFT));
        JPanel markdownToolbar = new JPanel(new FlowLayout(FlowLayout.CENTER, 12, 4));

        JComboBox<String> headingDropdown = new JComboBox<>(new String[]{"Normal", "H1", "H2", "H3", "H4", "H5", "H6"});
        JButton list = new JButton("List");
        JButton bold = new JButton("\uD835\uDC01");
        JButton italic = new JButton("\uD835\uDC3C");
        JButton strike = new JButton("S\u0336");
        JButton underline = new JButton("U");

        JPanel statusPanel = new JPanel(new BorderLayout());
        JPanel statusLeft = new JPanel(new FlowLayout(FlowLayout.LEFT, 12, 0));
        JPanel statusRight = new JPanel(new FlowLayout(FlowLayout.RIGHT, 12, 0));
        JPanel editorPanel = new JPanel(new BorderLayout());

        JLabel findLabel = new JLabel("Find:");
        JLabel replaceLabel = new JLabel("Replace:");
        JLabel status = new JLabel("Ln 1, Col 1");
        JLabel characterCount = new JLabel("Characters: 0");
        JComboBox<String> languageSelector = new JComboBox<>(new String[] {
            "Auto Detect", "Plain Text", "Markdown List", "HTML", "CSS",
            "JavaScript", "JAVA", "Python", "C", "C++", "C#", "RUST"
        });
        // will add a option on Pane to add language 
        JButton preview = new JButton("Go Live");
        JButton previous = new JButton("\u2191");
        JButton next = new JButton("\u2193");
        JButton replaceOne = new JButton("Replace");
        JButton replaceEvery = new JButton("Replace All");
        JButton closeSearch = new JButton("X");
        JCheckBoxMenuItem wordWrap = new JCheckBoxMenuItem("Word Wrap");
        JCheckBoxMenuItem darkModeItem = new JCheckBoxMenuItem("Dark Mode");

        markdownToolbar.setLayout(new FlowLayout(FlowLayout.CENTER, 12, 6));
        headingDropdown.setPreferredSize(new Dimension(90, 28));
        list.setPreferredSize(new Dimension(48, 28));
        bold.setPreferredSize(new Dimension(30, 28));
        italic.setPreferredSize(new Dimension(30, 28));
        strike.setPreferredSize(new Dimension(30, 28));
        underline.setPreferredSize(new Dimension(30, 28));
        headingDropdown.setFont(new Font("Arial", Font.PLAIN, 12));
        list.setFont(new Font("Arial", Font.PLAIN, 12));

        // Shortcuts
        languageSelector.setSelectedItem("Plain Text");
        find.setAccelerator(KeyStroke.getKeyStroke("ctrl F"));
        replace.setAccelerator(KeyStroke.getKeyStroke("ctrl H"));
        newFile.setAccelerator(KeyStroke.getKeyStroke("ctrl N"));
        openFile.setAccelerator(KeyStroke.getKeyStroke("ctrl O"));
        saveFile.setAccelerator(KeyStroke.getKeyStroke("ctrl S"));
        goToLine.setAccelerator(KeyStroke.getKeyStroke("ctrl G"));
        saveAs.setAccelerator(KeyStroke.getKeyStroke("ctrl shift S"));
        undo.setAccelerator(KeyStroke.getKeyStroke("ctrl Z"));
        redo.setAccelerator(KeyStroke.getKeyStroke("ctrl Y"));
        print.setAccelerator(KeyStroke.getKeyStroke("ctrl P"));
        increaseFont.setAccelerator(KeyStroke.getKeyStroke("ctrl +"));
        decreaseFont.setAccelerator(KeyStroke.getKeyStroke("ctrl -"));
        resetFont.setAccelerator(KeyStroke.getKeyStroke("ctrl 0"));
        exit.setAccelerator(KeyStroke.getKeyStroke("ctrl Q"));
        frame.getRootPane().getInputMap(JComponent.WHEN_IN_FOCUSED_WINDOW).put(KeyStroke.getKeyStroke("alt L"), "logoReveal");
        text.getInputMap().put(KeyStroke.getKeyStroke("F5"), "insertDateTime");
        text.getInputMap(JComponent.WHEN_FOCUSED).put(KeyStroke.getKeyStroke("shift ENTER"), "newLine");
        text.getInputMap(JComponent.WHEN_FOCUSED).put(KeyStroke.getKeyStroke("ENTER"), "autoIndent");
        frame.getRootPane().getInputMap(JComponent.WHEN_IN_FOCUSED_WINDOW).put(KeyStroke.getKeyStroke("F3"), "findNext");
        frame.getRootPane().getInputMap(JComponent.WHEN_IN_FOCUSED_WINDOW).put(KeyStroke.getKeyStroke("shift F3"), "findPrevious");
        frame.getRootPane().getInputMap(JComponent.WHEN_IN_FOCUSED_WINDOW).put(KeyStroke.getKeyStroke("alt Z"), "focusMode");
        text.getInputMap(JComponent.WHEN_FOCUSED).put(KeyStroke.getKeyStroke("control shift UP"), "moveLineUp");
        text.getInputMap(JComponent.WHEN_FOCUSED).put(KeyStroke.getKeyStroke("control shift DOWN"), "moveLineDown");
        text.getInputMap(JComponent.WHEN_FOCUSED).put(KeyStroke.getKeyStroke("control D"), "duplicateLine");
        text.getInputMap(JComponent.WHEN_FOCUSED).put(KeyStroke.getKeyStroke("control L"), "selectLine");
        text.getInputMap(JComponent.WHEN_FOCUSED).put(KeyStroke.getKeyStroke("TAB"), "indent");
        text.getInputMap(JComponent.WHEN_FOCUSED).put(KeyStroke.getKeyStroke("shift TAB"), "outdent");
        text.getInputMap(JComponent.WHEN_FOCUSED).put(KeyStroke.getKeyStroke("control SLASH"), "toggleComment");
        text.getInputMap(JComponent.WHEN_FOCUSED).put(KeyStroke.getKeyStroke("control B"), "formatBold");
        text.getInputMap(JComponent.WHEN_FOCUSED).put(KeyStroke.getKeyStroke("control I"), "formatItalic");
        text.getInputMap(JComponent.WHEN_FOCUSED).put(KeyStroke.getKeyStroke("control U"), "formatUnderline");
        text.getInputMap(JComponent.WHEN_FOCUSED).put(KeyStroke.getKeyStroke("control shift X"), "formatStrike");

        loadSettings(fontSize, wordWrap);
        for (File recentFile : new ArrayList<>(recentFiles)) {
            addRecentFile(recentMenu, recentFile, frame, languageSelector, fontSize, wordWrap);
        }
        darkModeItem.setSelected(darkMode);

        darkModeItem.addActionListener(e -> {
            darkMode = darkModeItem.isSelected();
            applyTheme(frame);
            saveSettings(fontSize[0], wordWrap);
        });

        // Listensers
        text.addCaretListener(e -> {
            try {
                int line = text.getLineOfOffset(e.getDot());
                int column = e.getDot() - text.getLineStartOffset(line);

                status.setText("Ln " + (line + 1) + ", Col " + (column + 1));
            } catch (BadLocationException ex) {
                status.setText("Ln 1, Col 1");
            }
        });
        text.getDocument().addUndoableEditListener(e -> {
            if (!text.isformatting()) undoManager.addEdit(e.getEdit());
        });
        text.getDocument().addDocumentListener(new DocumentListener() {
            public void insertUpdate(DocumentEvent e) {
                changed = true;
                updateTitle(frame);
                SwingUtilities.invokeLater(text::formatText);
            }

            public void removeUpdate(DocumentEvent e) {
                changed = true;
                updateTitle(frame);
                SwingUtilities.invokeLater(text::formatText);
            }

            public void changedUpdate(DocumentEvent e) {
                if (text.isformatting()) return;
                changed = true;
                updateTitle(frame);
            }
        });

        undo.addActionListener(e -> {
            if (undoManager.canUndo()) undoManager.undo();
        });
        redo.addActionListener(e -> {
            if (undoManager.canRedo()) undoManager.redo();
        });
        cut.addActionListener(e -> text.cut());
        copy.addActionListener(e -> text.copy());
        paste.addActionListener(e -> text.paste());
        text.getActionMap().put("insertDateTime", new AbstractAction() {
            public void actionPerformed(ActionEvent e) {
                String dateTime = java.time.LocalDateTime.now().format(java.time.format.DateTimeFormatter.ofPattern("hh:mm a dd-MM-yyyy"));
                text.replaceSelection(dateTime);
            }
        });
        text.getActionMap().put("autoIndent", new AbstractAction() {
            public void actionPerformed(ActionEvent e) {
                autoIndent(languageSelector);
            }
        });
        selectAll.addActionListener(e -> text.selectAll());
        headingDropdown.addActionListener(e -> {
            String selected = (String) headingDropdown.getSelectedItem();

            if (selected != null && selected.matches("H[1-6]")) {
                int level = Character.getNumericValue(selected.charAt(1));
                wrapSelection("<h" + level + ">", "</h" + level + ">");     // fav logic #152
            }
        
            headingDropdown.setSelectedIndex(0);
        });
        text.getActionMap().put("moveLineUp", new AbstractAction() {
            public void actionPerformed(ActionEvent e) {
                moveLine(-1);
            }
        });
        text.getActionMap().put("moveLineDown", new AbstractAction() {
            public void actionPerformed(ActionEvent e) {
                moveLine(1);
            }
        });
        bold.addActionListener(e -> wrapSelection("<b>", "</b>"));
        italic.addActionListener(e -> wrapSelection("<i>", "</i>"));
        strike.addActionListener(e -> wrapSelection("<s>", "</s>"));
        underline.addActionListener(e -> wrapSelection("<u>", "</u>"));
        text.getActionMap().put("formatBold", new AbstractAction() {
            public void actionPerformed(ActionEvent e) {
                wrapSelection("<b>", "</b>");
            }
        });
        text.getActionMap().put("formatItalic", new AbstractAction() {
            public void actionPerformed(ActionEvent e) {
                wrapSelection("<i>", "</i>");
            }
        });
        text.getActionMap().put("formatUnderline", new AbstractAction() {
            public void actionPerformed(ActionEvent e) {
                wrapSelection("<u>", "</u>");
            }
        });
        text.getActionMap().put("formatStrike", new AbstractAction() {
            public void actionPerformed(ActionEvent e) {
                wrapSelection("<s>", "</s>");
            }
        });
        text.getActionMap().put("toggleComment", new AbstractAction() {
            public void actionPerformed(ActionEvent e) {
                toggleComment(languageSelector);
            }
        });
        frame.getRootPane().getActionMap().put("logoReveal", new AbstractAction() {
            @Override
            public void actionPerformed(ActionEvent e) {
                showLogoReveal(frame, icon);
            }
        });
        text.getActionMap().put("duplicateLine", new AbstractAction() {
            public void actionPerformed(ActionEvent e) {
                try {
                    int caret = text.getCaretPosition();
                    int line = text.getLineOfOffset(caret);
                    int start = text.getLineStartOffset(line);
                    int end = text.getLineEndOffset(line);
                    String content = text.getText();
                    boolean hasNewline = end > start && content.charAt(end - 1) == '\n';
                    int contentEnd = hasNewline ? end - 1 : end;
                    String lineText = text.getText(start, contentEnd - start);
                    int caretOffset = caret - start;
                    String duplicate = hasNewline ? lineText + "\n" : "\n" + lineText;
                    text.insert(duplicate, end);
                    int duplicateStart = hasNewline ? end : end + 1;
                    text.setCaretPosition(duplicateStart + Math.min(caretOffset, lineText.length()));
                } catch (BadLocationException ex) {
                    JOptionPane.showMessageDialog(null, "Could not duplicate line.");
                }
            }
        });
        text.getActionMap().put("selectLine", new AbstractAction() {
            public void actionPerformed(ActionEvent e) {
                try {
                    int caret = text.getCaretPosition();
                    int line = text.getLineOfOffset(caret);
                    int start = text.getLineStartOffset(line);
                    int end = text.getLineEndOffset(line);
                
                    if (end > start && text.getText(end - 1, 1).equals("\n")) {
                        end--;
                    }
                
                    text.select(start, end);
                } catch (BadLocationException ex) {
                    JOptionPane.showMessageDialog(null, "Could not select line.");
                }
            }
        });
        text.getActionMap().put("indent", new AbstractAction() {
            public void actionPerformed(ActionEvent e) {
                changeIndent(false, languageSelector);
            }
        });
        text.getActionMap().put("outdent", new AbstractAction() {
            public void actionPerformed(ActionEvent e) {
                changeIndent(true, languageSelector);
            }
        });
        setIndentSize.addActionListener(e -> {
            String input = JOptionPane.showInputDialog(frame, "Spaces per indent:", indentSize);

            if (input == null) return;

            try {
                int size = Integer.parseInt(input);
            
                if (size < 1 || size > 16) {
                    JOptionPane.showMessageDialog(frame, "Enter a value from 1 to 16.");
                    return;
                }
            
                indentSize = size;
                saveSettings(fontSize[0], wordWrap);
            } catch (NumberFormatException ex) {
                JOptionPane.showMessageDialog(frame, "Enter a valid number.");
            }
        });
        increaseFont.addActionListener(e -> {
            if (fontSize[0] < 48) {
                fontSize[0]++;
                text.setFont(text.getFont().deriveFont((float) fontSize[0]));
                saveSettings(fontSize[0], wordWrap);
            }
        });
        decreaseFont.addActionListener(e -> {
            if (fontSize[0] > 8) {
                fontSize[0]--;
                text.setFont(text.getFont().deriveFont((float) fontSize[0]));
                saveSettings(fontSize[0], wordWrap);
            }
        });
        resetFont.addActionListener(e -> {
            fontSize[0] = defaultFontSize;
            text.setFont(text.getFont().deriveFont((float) fontSize[0]));
            saveSettings(fontSize[0], wordWrap);
        });
        newFile.addActionListener(e -> {
            if (confirm(frame)) {
                text.setText("");
                currentFile = null;
                changed = false;
                undoManager.discardAllEdits();
                updateTitle(frame);
            }
        });
        openFile.addActionListener(e -> {
            if (!confirm(frame)) return;

            JFileChooser chooser = new JFileChooser();

            if (chooser.showOpenDialog(frame) == JFileChooser.APPROVE_OPTION) {
                try {
                    File selectedFile = chooser.getSelectedFile();
                    String content = Files.readString(selectedFile.toPath());

                    currentFile = selectedFile;
                    text.setText(content);
                    detectLanguage(currentFile, languageSelector);
                    addRecentFile(recentMenu, currentFile, frame, languageSelector, fontSize, wordWrap);

                    changed = false;
                    undoManager.discardAllEdits();
                    updateTitle(frame);
                } catch (Exception ex) {
                    JOptionPane.showMessageDialog(frame, "Could not open file");
                }
            }
        });
        print.addActionListener(e -> {
            try {
                text.print();
            } catch (java.awt.print.PrinterException ex) {
                JOptionPane.showMessageDialog(frame, "Could not print the document.");
            }
        });
        find.addActionListener(e -> {
            searchPanel.setVisible(true);
            replaceLabel.setVisible(false);
            replaceField.setVisible(false);
            replaceOne.setVisible(false);
            replaceEvery.setVisible(false);
            findField.requestFocus();
            findField.selectAll();
        });
        replace.addActionListener(e -> {
            searchPanel.setVisible(true);
            replaceLabel.setVisible(true);
            replaceField.setVisible(true);
            replaceOne.setVisible(true);
            replaceEvery.setVisible(true);
            findField.requestFocus();
            findField.selectAll();
        });
        frame.getRootPane().getActionMap().put("findNext", new AbstractAction() {
            public void actionPerformed(java.awt.event.ActionEvent e) {
                next.doClick();
            }
        });
        frame.getRootPane().getActionMap().put("findPrevious", new AbstractAction() {
            public void actionPerformed(java.awt.event.ActionEvent e) {
                previous.doClick();
            }
        });
        goToLine.addActionListener(e -> {
            String input = JOptionPane.showInputDialog(frame, "Line number:");
            if (input == null) return;

            try {
                int line = Integer.parseInt(input);
                if (line < 1 || line > text.getLineCount()) {
                    JOptionPane.showMessageDialog(frame, "Line number out of range");
                    return;
                }

                int position = text.getLineStartOffset(line - 1);
                text.setCaretPosition(position);
                text.requestFocus();
            } catch (NumberFormatException | BadLocationException ex) {
                JOptionPane.showMessageDialog(frame, "Enter a valid line number");
            }
        });
        wordWrap.addActionListener(e -> {
            text.setLineWrap(wordWrap.isSelected());
            text.setWrapStyleWord(wordWrap.isSelected());
            saveSettings(fontSize[0], wordWrap);
        });
        saveFile.addActionListener(e -> save(frame, languageSelector));
        saveAs.addActionListener(e -> {
            JFileChooser chooser = new JFileChooser();

            if (chooser.showSaveDialog(frame) == JFileChooser.APPROVE_OPTION) {
                File oldFile = currentFile;
                currentFile = addSelectedExtension(chooser.getSelectedFile(), languageSelector);
                save(frame, languageSelector);
                if (changed) currentFile = oldFile;
            }
        });
        exit.addActionListener(e -> {
            if (confirm(frame)) {
                saveSettings(fontSize[0], wordWrap);
                frame.dispose();
            }
        });
        hackatimeSetup.addActionListener(e -> setupHackatime(frame));
        preview.addActionListener(e -> {
            if (currentFile == null || changed) {
                save(frame, languageSelector);
            }
            if (currentFile == null || changed) return;
            if (!currentFile.getName().toLowerCase().endsWith(".html")) {
                JOptionPane.showMessageDialog(frame, "Bruh Save the file as HTML first.");
                return;
            }

            try {
                Desktop.getDesktop().browse(currentFile.toURI());
            } catch (Exception ex) {
                JOptionPane.showMessageDialog(frame, "Couldnt open the Browser!");
            }
        });

        // Ribbon bar || Title Bar idk
        file.add(newFile);
        file.add(openFile);
        file.add(saveFile);
        file.add(saveAs);
        file.add(recentMenu);
        file.add(print);
        file.addSeparator();
        file.add(exit);

        edit.add(undo);
        edit.add(redo);
        edit.addSeparator();
        edit.add(cut);
        edit.add(copy);
        edit.add(paste);
        edit.addSeparator();
        edit.add(find);
        edit.add(replace);
        edit.add(goToLine);
        edit.add(selectAll);

        view.add(increaseFont);
        view.add(decreaseFont);
        view.add(resetFont);
        view.addSeparator();
        view.add(wordWrap);
        view.add(darkModeItem);
        view.add(setIndentSize);

        bar.setBorder(BorderFactory.createEmptyBorder(3, 8, 3, 8));
        bar.add(file);
        bar.add(Box.createHorizontalStrut(6));
        bar.add(edit);
        bar.add(Box.createHorizontalStrut(6));
        bar.add(view);
        bar.add(Box.createHorizontalGlue());
        bar.add(extensions);

        markdownToolbar.add(headingDropdown);   
        markdownToolbar.add(list);
        markdownToolbar.add(bold);
        markdownToolbar.add(italic);
        markdownToolbar.add(strike);
        markdownToolbar.add(underline);

        // loadSettings(fontSize, wordWrap);
        frame.setJMenuBar(bar);
        markdownToolbar.setBorder(BorderFactory.createEmptyBorder(3, 0, 3, 0));
        statusPanel.setBorder(BorderFactory.createEmptyBorder(4, 8, 4, 8));
        statusLeft.setBorder(BorderFactory.createEmptyBorder(0, 2, 0, 0));
        statusRight.setBorder(BorderFactory.createEmptyBorder(0, 2, 0, 0));
        statusLeft.add(wordCount);
        statusLeft.add(status);
        statusLeft.add(characterCount);
        statusPanel.add(statusLeft, BorderLayout.WEST);
        preview.setPreferredSize(new Dimension(90, 29));
        preview.setMargin(new Insets(4, 10, 4, 10));
        statusRight.add(hackatimeTime);
        statusRight.add(preview);
        statusRight.add(languageSelector);

        extensions.add(hackatimeSetup);
        statusPanel.add(statusRight, BorderLayout.EAST);
        frame.add(statusPanel, BorderLayout.SOUTH);
        text.setMargin(new Insets(0, 5, 0, 0));

        text.getDocument().addDocumentListener(new DocumentListener() {
            public void insertUpdate(DocumentEvent e) {
                updateSearch();
                characterCount.setText("    Character: " + text.getText().length());
                updateWordCount();
            }

            public void removeUpdate(DocumentEvent e) {
                updateSearch();
                characterCount.setText("    Character: " + text.getText().length());
                updateWordCount();
            }

            public void changedUpdate(DocumentEvent e) {
                if (text.isformatting()) return;
                updateSearch();
                characterCount.setText("    Character: " + text.getText().length());
                updateWordCount();
            }
        });

        // invalid getInputMap(KeyStroke, String) signature with getInputMap(JComponent.WHEN_FOCUSED).put(...)
        text.getInputMap(JComponent.WHEN_FOCUSED).put(KeyStroke.getKeyStroke("control H"), "replace");
        text.getActionMap().put("replace", new AbstractAction() {
            public void actionPerformed(java.awt.event.ActionEvent e) {
                replace.doClick();
            }
        });

        text.getInputMap(JComponent.WHEN_FOCUSED).put(KeyStroke.getKeyStroke("shift SPACE"), "newLine");
        text.getActionMap().put("newLine", new AbstractAction() {
            public void actionPerformed(java.awt.event.ActionEvent e) {
                text.replaceSelection("\n");
            }
        });
        text.setTransferHandler(new TransferHandler() {
            @Override
            public boolean canImport(TransferSupport support) {
                return support.isDataFlavorSupported(DataFlavor.javaFileListFlavor);
            }
        
            @Override
            public boolean importData(TransferSupport support) {
                if (!canImport(support)) return false;
            
                try {
                    java.util.List<File> files = (java.util.List<File>)support.getTransferable().getTransferData(DataFlavor.javaFileListFlavor);
                
                    if (files.isEmpty() || !confirm(frame)) return false;
                
                    File file = files.get(0);
                    if (!file.isFile()) return false;
                
                    String content = Files.readString(file.toPath());
                    text.setText(content);
                    currentFile = file;
                    detectLanguage(currentFile, languageSelector);
                    changed = false;
                    undoManager.discardAllEdits();
                    updateTitle(frame);
                    addRecentFile(recentMenu, currentFile, frame, languageSelector, fontSize, wordWrap);
                    return true;
                } catch (Exception ex) {
                    JOptionPane.showMessageDialog(frame, "Could not open dropped file.");
                    return false;
                }
            }
        });

        JScrollPane scroll = new JScrollPane(text);

        editorPanel.add(markdownToolbar, BorderLayout.NORTH);
        editorPanel.add(scroll, BorderLayout.CENTER);
        frame.add(editorPanel, BorderLayout.CENTER);

        searchPanel.add(findLabel);
        searchPanel.add(findField);
        searchPanel.add(matchCase);
        searchPanel.add(previous);
        searchPanel.add(next);
        searchPanel.add(matchCount);
        searchPanel.add(replaceLabel);
        searchPanel.add(replaceField);
        searchPanel.add(replaceOne);
        searchPanel.add(replaceEvery);
        searchPanel.add(closeSearch);
        searchPanel.setVisible(false);
        frame.add(searchPanel, BorderLayout.NORTH);
        boolean[] focusMode = {false};

        frame.getRootPane().getActionMap().put("focusMode", new AbstractAction() {
            @Override
            public void actionPerformed(ActionEvent e) {
                focusMode[0] = !focusMode[0];
            
                bar.setVisible(!focusMode[0]);
                markdownToolbar.setVisible(!focusMode[0]);
                statusPanel.setVisible(!focusMode[0]);
            
                frame.revalidate();
                frame.repaint();
                text.requestFocusInWindow();
            }
        });

        replaceLabel.setVisible(false);
        replaceField.setVisible(false);
        replaceOne.setVisible(false);
        replaceEvery.setVisible(false);

        findField.getDocument().addDocumentListener(new DocumentListener() {
            public void insertUpdate(DocumentEvent e) {
                updateSearch();
            }

            public void removeUpdate(DocumentEvent e) {
                updateSearch();
            }

            public void changedUpdate(DocumentEvent e) {
                updateSearch();
            }
        });
        matchCase.addActionListener(e -> updateSearch());
        previous.addActionListener(e -> {
            if (!matches.isEmpty()) {
                int index = matches.indexOf(text.getSelectionStart());
                selectMatch(index == -1 ? matches.size() - 1 : index - 1);
            }
        });
        next.addActionListener(e -> {
            if (!matches.isEmpty()) {
                int index = matches.indexOf(text.getSelectionStart());
                selectMatch(index == -1 ? 0 : index + 1);
            }
        });
        replaceOne.addActionListener(e -> replaceCurrent());
        replaceEvery.addActionListener(e -> replaceAll());
        closeSearch.addActionListener(e -> {
            searchPanel.setVisible(false);
            text.getHighlighter().removeAllHighlights();
            currentHighlight = null;
            text.requestFocus();
        });

        frame.getRootPane().getInputMap(JComponent.WHEN_IN_FOCUSED_WINDOW).put(KeyStroke.getKeyStroke("control F"), "find");
        frame.getRootPane().getActionMap().put("find", new AbstractAction() {
            public void actionPerformed(java.awt.event.ActionEvent e) {
                find.doClick();
            }
        });
        frame.getRootPane().getInputMap(JComponent.WHEN_IN_FOCUSED_WINDOW).put(KeyStroke.getKeyStroke("control H"), "replace");
        frame.getRootPane().getActionMap().put("replace", new AbstractAction() {
            public void actionPerformed(java.awt.event.ActionEvent e) {
                replace.doClick();
            }
        });
        // frame.getRootPane().getInputMap(JComponent.WHEN_IN_FOCUSED_WINDOW).put(KeyStroke.getKeyStroke("control G"), "goToLine");
        // frame.setSize(900, 600);
        frame.setSize(1050, 650);
        // frame.setExtendedState(JFrame.MAXIMIZED_BOTH);
        frame.setDefaultCloseOperation(JFrame.DO_NOTHING_ON_CLOSE);
        frame.addWindowListener(new java.awt.event.WindowAdapter() {
            public void windowClosing(java.awt.event.WindowEvent e) {
                // if (confirm(frame)) frame.dispose();
                if (confirm(frame)) {
                    saveSettings(fontSize[0], wordWrap);
                    frame.dispose();
                }
            }
        });
        updateTitle(frame);
        applyTheme(frame);
        frame.setLocationRelativeTo(null);
        frame.setVisible(true);
        updateHackatime();
        new Timer(300000, e -> updateHackatime()).start();
        if (getApiKey().isEmpty()) {
            SwingUtilities.invokeLater(() -> setupHackatime(frame));
        }
    }

    static void addRecentFile(JMenu recentMenu, File file, JFrame frame, JComboBox<String> languageSelector, int[] fontSize, JCheckBoxMenuItem wordWrap) {
        recentFiles.remove(file);
        recentFiles.add(0, file);
        while (recentFiles.size() > 10) {
            recentFiles.remove(recentFiles.size() - 1);
        }
        recentMenu.removeAll();

        for (File recentFile : recentFiles) {
            JMenuItem item = new JMenuItem(recentFile.getName());

            item.addActionListener(e -> {
                if (!confirm(frame)) return;

                try {
                    text.setText(Files.readString(recentFile.toPath()));
                    currentFile = recentFile;
                    detectLanguage(currentFile, languageSelector);
                    changed = false;
                    undoManager.discardAllEdits();
                    updateTitle(frame);
                    addRecentFile(recentMenu, recentFile, frame, languageSelector, fontSize, wordWrap);
                } catch (Exception ex) {
                    JOptionPane.showMessageDialog(frame, "Could not open file");
                }
            });

            recentMenu.add(item);
        }
        saveSettings(fontSize[0], wordWrap);
    }

    static File hackatimeConfig = new File(System.getProperty("user.home"), ".wakatime.cfg");

    static String getApiKey() {
        if (!hackatimeConfig.exists()) return "";  // return:? 

        try {
            boolean settings = false;

            for (String line : Files.readAllLines(hackatimeConfig.toPath())) {
                String value = line.trim();

                if (value.startsWith("[")) {
                    settings = value.equalsIgnoreCase("[settings]");
                    continue;
                }

                if (settings && value.contains("=")) {
                    String[] parts = value.split("=", 2);

                    if (parts[0].trim().equals("api_key")) {
                        return parts[1].trim();
                    }
                }
            }
        } catch (Exception e) {
            System.err.println("Could not read Hackatime settings.");
        }

        return "";
    }

    static void saveApiKey(String key) throws IOException {
        List<String> lines = new ArrayList<>();

        if (hackatimeConfig.exists()) {
            lines.addAll(Files.readAllLines(hackatimeConfig.toPath()));
        }

        int start = -1;
        int end = lines.size();

        for (int i = 0; i < lines.size(); i++) {
            String line = lines.get(i).trim();

            if (line.equalsIgnoreCase("[settings]")) {
                start = i;
            } 
            else if (start != -1 && line.startsWith("[")) {
                end = i;
                break;
            }
        }

        if (start == -1) {
            if (!lines.isEmpty()) lines.add("");
            lines.add("[settings]");
            lines.add("api_url = https://hackatime.hackclub.com/api/hackatime/v1");
            lines.add("api_key = " + key);
        } else {
            boolean hasUrl = false;
            boolean hasKey = false;

            for (int i = start + 1; i < end; i++) {
                String line = lines.get(i).trim();

                if (!line.contains("=")) continue;

                String name = line.split("=", 2)[0].trim();

                if (name.equals("api_key")) {
                    lines.set(i, "api_key = " + key);
                    hasKey = true;
                } 
                // else if (api.equals("api")) {
                //     lines.set(i, "api = https://hackatime.hackclub.com/api/hackatime/v1");
                //     hasUrl = true;
                // }
                else if (name.equals("api_url")) {
                    lines.set(i, "api_url = https://hackatime.hackclub.com/api/hackatime/v1");
                    hasUrl = true;
                }
            }

            List<String> added = new ArrayList<>();

            if (!hasUrl) {
                added.add("api_url = https://hackatime.hackclub.com/api/hackatime/v1");
            }

            if (!hasKey) {
                added.add("api_key = " + key);
            }

            lines.addAll(end, added);
        }

        Files.write(hackatimeConfig.toPath(), lines);
    }

    static void setupHackatime(JFrame frame) {
        JPasswordField keyField = new JPasswordField(28);
        keyField.setText(getApiKey());

        Object[] message = {    "Enter your Hackatime API key:", keyField, "Your key will be saved locally."    };

        int result = JOptionPane.showConfirmDialog(
            frame,
            message,
            "Hackatime Setup",
            JOptionPane.OK_CANCEL_OPTION,
            JOptionPane.PLAIN_MESSAGE
        );

        if (result != JOptionPane.OK_OPTION) return;

        String key = new String(keyField.getPassword()).trim();

        if (key.isEmpty()) {
            JOptionPane.showMessageDialog(frame, "API key cannot be empty.");
            return;
        }

        try {
            saveApiKey(key);
            updateHackatime();
            JOptionPane.showMessageDialog(frame, "Hackatime configured successfully!");
        } catch (IOException e) {
            JOptionPane.showMessageDialog(frame, "Could not save Hackatime settings.");
        }
    }

    static void updateHackatime() {
        if (getApiKey().isEmpty()) {
            hackatimeTime.setText("Hackatime: Setup required");
            return;
        }

        new SwingWorker<String, Void>() {
            protected String doInBackground() throws Exception {
                File cli = new File(
                    System.getProperty("user.home"),
                    ".wakatime/wakatime-cli-windows-amd64.exe"
                );

                if (!cli.exists()) return "CLI not found";

                Process process = new ProcessBuilder(
                    cli.getAbsolutePath(), "--today"
                ).redirectErrorStream(true).start();

                StringBuilder output = new StringBuilder();

                try (BufferedReader reader = new BufferedReader(new InputStreamReader(process.getInputStream()))) {
                    String line;

                    while ((line = reader.readLine()) != null) {
                        output.append(line);
                    }
                }

                int exitCode = process.waitFor();

                return exitCode == 0 ? output.toString() : "Unavailable";
            }

            protected void done() {
                try {
                    hackatimeTime.setText("Hackatime: " + get());
                } catch (Exception e) {
                    hackatimeTime.setText("Hackatime: Unavailable");
                }
            }
        }.execute();
    }

    static void wrapSelection(String before, String after) {
        int start = text.getSelectionStart();
        int end = text.getSelectionEnd();
        String selected = text.getText().substring(start, end);

        if (start == end) {
            text.replaceRange(before + after, start, end);
            text.setCaretPosition(start + before.length());
        } 
        else if (selected.startsWith(before) && selected.endsWith(after)
                && selected.length() >= before.length() + after.length()) {
            String unwrapped = selected.substring(before.length(), selected.length() - after.length());
            text.replaceRange(unwrapped, start, end);
            text.select(start, start + unwrapped.length());
        } 
        else {
            String formatted = before + selected + after;
            text.replaceRange(formatted, start, end);
            text.select(start + before.length(), start + before.length() + selected.length());
        }

        text.requestFocusInWindow();
    }

    static void insertLink() {
        int start = text.getSelectionStart();
        int end = text.getSelectionEnd();
        String selected = text.getText().substring(start, end);

        if (start == end) {
            text.replaceRange("[]()", start, end);
            text.setCaretPosition(start + 1);
        } 
        else {
            String linkText = "[" + selected + "]()";
            text.replaceRange(linkText, start, end);
            text.setCaretPosition(start + linkText.length() - 4);
            text.moveCaretPosition(start + 1 + selected.length());
        }

        text.requestFocusInWindow();
    }

    static void insertTable() {
        String template = "| Column 1 | Column 2 |\n| --- | --- |\n| Value 1 | Value 2 |"; //template 
        int start = text.getSelectionStart();
        int end = text.getSelectionEnd();

        text.replaceRange(template, start, end);
        text.setCaretPosition(start + template.indexOf("Value 1"));
        text.requestFocusInWindow();
    }

    static void insertLinePrefix(String prefix) {
        if (text.getDocument().getLength() == 0) {
            text.insert(prefix, 0);
            text.setCaretPosition(prefix.length());
            text.requestFocusInWindow();
            return;
        }

        int selectionStart = Math.max(0, text.getSelectionStart());
        int selectionEnd = Math.min(text.getDocument().getLength(), text.getSelectionEnd());

        try {
            int startLine = text.getLineOfOffset(selectionStart);
            int endLine = text.getLineOfOffset(selectionEnd);

            if (selectionEnd > selectionStart && selectionEnd == text.getLineStartOffset(endLine) && endLine > startLine) {
                endLine--;
            }

            int start = text.getLineStartOffset(startLine);
            int end = text.getLineEndOffset(endLine);
            String selected = text.getText(start, end - start);
            String[] lineArray = selected.split("\n", -1);

            StringBuilder result = new StringBuilder();

            for (int i = 0; i < lineArray.length; i++) {
                String line = lineArray[i].stripLeading();
                if (line.startsWith("#")) {
                    line = line.replaceFirst("^#{1,6}\\s*", "");
                }

                String updatedLine = prefix + line;
                result.append(updatedLine);

                if (i < lineArray.length - 1) {
                    result.append("\n");
                }
                // if (i > lineArray.length - 1) {
                //     terminal.append("\n");
                // }Z
            }

            String formatted = result.toString();
            text.replaceRange(formatted, start, Math.min(end, text.getDocument().getLength()));
            text.setCaretPosition(Math.min(start + formatted.length(), text.getDocument().getLength()));

        } catch (BadLocationException ex) {
            JOptionPane.showMessageDialog(null, "Could not format line.");
        }

        text.requestFocusInWindow();
    }

    static String getExtension(String language) {
        switch (language) {
            case "JAVA": return ".java";
            case "C": return ".c";
            case "RUST": return ".rs";
            case "C++": return ".cpp";
            case "HTML": return ".html";
            case "CSS": return ".css";
            case "JavaScript": return ".js";
            case "Python": return ".py";
            default: return ".txt";
        }
    }

    static File addSelectedExtension(File file, JComboBox<String> languageSelector) {
        String name = file.getName();
        int dot = name.lastIndexOf(".");

        if (dot > 0) {
            name = name.substring(0, dot);
        }

        String language = (String) languageSelector.getSelectedItem();
        if ("Auto Detect".equals(language)) {
            // language = "Normal";
            language = "Plain Text";
        }

        return new File(file.getParentFile(), name + getExtension(language));
    }

    static void autoIndent(JComboBox<String> languageSelector) {
        String language = (String) languageSelector.getSelectedItem();

        if (language == null || language.equals("Plain Text") || language.equals("Auto Detect")) {
            text.replaceSelection("\n");
            return;
        }

        try {
            int caret = text.getCaretPosition();
            int line = text.getLineOfOffset(caret);
            int lineStart = text.getLineStartOffset(line);

            String beforeCaret = text.getText(lineStart, caret - lineStart);
            String indentation = "";

            for (int i = 0; i < beforeCaret.length(); i++) {
                char ch = beforeCaret.charAt(i);

                if (ch == ' ' || ch == '\t') {
                    indentation += ch;
                } 
                else {
                    break;
                }
            }

            String prefix = indentation;

            if (language.equals("Markdown List")) {
                String trimmed = beforeCaret.substring(indentation.length());

                if (trimmed.startsWith("- ") || trimmed.startsWith("* ") || trimmed.startsWith("+ ")) {
                    prefix += trimmed.substring(0, 2);
                }
            }

            text.replaceSelection("\n" + prefix);

        } catch (BadLocationException ex) {
            text.replaceSelection("\n");
        }
    }

    static void moveLine(int direction) {
        try {
            int caret = text.getCaretPosition();
            int line = text.getLineOfOffset(caret);
            int targetLine = line + direction;

            if (targetLine < 0 || targetLine >= text.getLineCount()) return;

            int start = text.getLineStartOffset(Math.min(line, targetLine));
            int end = text.getLineEndOffset(Math.max(line, targetLine));

            String region = text.getText(start, end - start);
            boolean trailingNewline = region.endsWith("\n");

            String[] lines = region.split("\n", -1);
            int count = trailingNewline ? lines.length - 1 : lines.length;

            if (count < 2) return;

            int first = Math.min(line, targetLine) - Math.min(line, targetLine);
            String temp = lines[first];
            lines[first] = lines[first + 1];
            lines[first + 1] = temp;

            StringBuilder result = new StringBuilder();

            for (int i = 0; i < count; i++) {
                if (i > 0) result.append("\n");
                result.append(lines[i]);
            }

            if (trailingNewline) result.append("\n");

            text.replaceRange(result.toString(), start, end);

            int newLine = targetLine;
            int newStart = text.getLineStartOffset(newLine);
            text.setCaretPosition(Math.min(newStart, text.getDocument().getLength()));

        } catch (BadLocationException ex) {
            JOptionPane.showMessageDialog(null, "Could not move line.");
        }
    }

    static void detectLanguage(File file, JComboBox<String> languageSelector) {
        String name = file.getName().toLowerCase();
        String language = "Plain Text";

        if (name.endsWith(".java")) language = "JAVA";
        else if (name.endsWith(".c")) language = "C";
        else if (name.endsWith(".rs")) language = "RUST";
        else if (name.endsWith(".cpp") || name.endsWith(".cc") || name.endsWith(".cxx")) language = "C++";
        else if (name.endsWith(".html") || name.endsWith(".htm")) language = "HTML";
        else if (name.endsWith(".css")) language = "CSS";
        else if (name.endsWith(".js")) language = "JavaScript";
        else if (name.endsWith(".py")) language = "Python";

        if ("Auto Detect".equals(languageSelector.getSelectedItem())) return;
        languageSelector.setSelectedItem(language);
    }

    static boolean confirm(JFrame frame) {
        if (!changed) return true;

        int result = JOptionPane.showConfirmDialog(frame, "You have unsaved changes. Continue?", "Qery", JOptionPane.YES_NO_OPTION);

        return result == JOptionPane.YES_OPTION;
    }

    static void save(JFrame frame, JComboBox<String> languageSelector) {
        if (currentFile == null) {
            JFileChooser chooser = new JFileChooser();
            if (chooser.showSaveDialog(frame) != JFileChooser.APPROVE_OPTION) return;
            currentFile = addSelectedExtension(chooser.getSelectedFile(), languageSelector);
        }

        try {
            Files.writeString(currentFile.toPath(), text.getText());
            changed = false;
            updateTitle(frame);
        } catch (Exception ex) {
            JOptionPane.showMessageDialog(frame, "Could not save file");
        }
    }

    static void updateTitle(JFrame frame) {
        String name = currentFile == null ? "Untitled" : currentFile.getName();
        frame.setTitle((changed ? "* " : "") + name + " - Qery");
    }

    static void loadSettings(int[] fontSize, JCheckBoxMenuItem wordWrap) {
        if (!settingsFile.exists()) return;

        try (FileInputStream input = new FileInputStream(settingsFile)) {
            settings.load(input);
            darkMode = Boolean.parseBoolean(settings.getProperty("darkMode", "true"));

            indentSize = Integer.parseInt(settings.getProperty("indentSize", "4"));
            fontSize[0] = Integer.parseInt(
                settings.getProperty("fontSize", String.valueOf(defaultFontSize))
            );

            text.setFont(text.getFont().deriveFont((float) fontSize[0]));

            boolean wrap = Boolean.parseBoolean(settings.getProperty("wordWrap", "false"));
            wordWrap.setSelected(wrap);
            text.setLineWrap(wrap);
            text.setWrapStyleWord(wrap);

            recentFiles.clear();
            String savedRecent = settings.getProperty("recentFiles", "");

            for (String path : savedRecent.split("\\n")) {
                if (path.isBlank()) continue;

                File file = new File(path);
                if (file.exists() && file.isFile()) recentFiles.add(file);
            }
        } catch (Exception ex) {
            System.err.println("Could not load Qery settings: " + ex.getMessage());
        }
    }


    static void changeIndent(boolean outdent, JComboBox<String> languageSelector) {
        String indent = " ".repeat(indentSize);
        int selectionStart = text.getSelectionStart();
        int selectionEnd = text.getSelectionEnd();

        try {
            if (selectionStart == selectionEnd) {
                int line = text.getLineOfOffset(selectionStart);
                int lineStart = text.getLineStartOffset(line);

                if (!outdent) {
                    text.replaceSelection(indent);
                } else {
                    int removeStart = lineStart;
                    int removeEnd = selectionStart;

                    String beforeCaret = text.getText(removeStart, removeEnd - removeStart);
                    int spaces = 0;

                    while (spaces < indentSize && spaces < beforeCaret.length() && beforeCaret.charAt(beforeCaret.length() - spaces - 1) == ' ') {
                        spaces++;
                    }

                    if (spaces > 0) {
                        text.replaceRange("", selectionStart - spaces, selectionStart);
                    } 
                    else if (selectionStart > lineStart
                            && text.getText(selectionStart - 1, 1).equals("\t")) {
                        text.replaceRange("", selectionStart - 1, selectionStart);
                    }
                }

                return;
            }

            int startLine = text.getLineOfOffset(selectionStart);
            int endLine = text.getLineOfOffset(selectionEnd);

            if (selectionEnd == text.getLineStartOffset(endLine)) {
                endLine--;
            }

            int start = text.getLineStartOffset(startLine);
            int end = text.getLineEndOffset(endLine);
            String content = text.getText(start, end - start);
            String[] lines = content.split("\n", -1);
            StringBuilder result = new StringBuilder();

            for (int i = 0; i < lines.length; i++) {
                String line = lines[i];

                if (outdent) {
                    if (line.startsWith("\t")) {
                        line = line.substring(1);
                    } 
                    else {
                        int spaces = 0;

                        while (spaces < indentSize && spaces < line.length() && line.charAt(spaces) == ' ') {
                            spaces++;
                        }

                        line = line.substring(spaces);
                    }
                } 
                else {
                    line = indent + line;
                }

                result.append(line);

                if (i < lines.length - 1) {
                    result.append("\n");
                }
            }

            text.replaceRange(result.toString(), start, end);
            text.select(start, start + result.length());

        } catch (BadLocationException ex) {
            JOptionPane.showMessageDialog(null, "Could not change indentation.");
        }
    }

    static void updateSearch() {
        Highlighter highlighter = text.getHighlighter();
        highlighter.removeAllHighlights();
        matches.clear();
        currentHighlight = null;
        normalHighlights.clear();

        String content = text.getText();
        String word = findField.getText();

        if (word.isEmpty()) {
            matchCount.setText("0 of 0");
            return;
        }

        for (int i = 0; i <= content.length() - word.length(); i++) {
            if (content.regionMatches(!matchCase.isSelected(), i, word, 0, word.length())) {
                matches.add(i);

                try {
                    normalHighlights.add(highlighter.addHighlight(i, i + word.length(), normalPainter));
                } catch (BadLocationException e) {
                    e.printStackTrace();
                }

                i = i + word.length() - 1;
            }
        }

        if (matches.isEmpty()) {
            matchCount.setText("0 of 0");
        } 
        else {
            selectMatch(0);
        }
    }

    static void toggleComment(JComboBox<String> languageSelector) {
        String language = (String) languageSelector.getSelectedItem();
        String comment;
        boolean html = false;

        if ("JAVA".equals(language) || "C".equals(language)
             || "C++".equals(language) || "JavaScript".equals(language)
             || "CSS".equals(language) || "RUST".equals(language)
             || "C#".equals(language)) {
            comment = "//";
        } 
        else if ("Python".equals(language)) {
            comment = "#";
        } 
        else if ("HTML".equals(language)) {
            comment = "<!--";
            html = true;
        } 
        else {
            return;
        }

        int selectionStart = text.getSelectionStart();
        int selectionEnd = text.getSelectionEnd();

        try {
            int startLine = text.getLineOfOffset(selectionStart);
            int endLine = text.getLineOfOffset(selectionEnd);

            if (selectionEnd > selectionStart && selectionEnd == text.getLineStartOffset(endLine)) {
                endLine--;
            }

            int start = text.getLineStartOffset(startLine);
            int end = text.getLineEndOffset(endLine);
            String selected = text.getText(start, end - start);

            if (html) {
                String trimmed = selected.trim();

                if (trimmed.startsWith("<!--") && trimmed.endsWith("-->")) {
                    int open = selected.indexOf("<!--");
                    int close = selected.lastIndexOf("-->");
                    selected = selected.substring(0, open) + selected.substring(open + 4, close) + selected.substring(close + 3);
                } else {
                    selected = "<!--" + selected + "-->";
                }
            } else {
                String[] lines = selected.split("\n", -1);
                boolean allCommented = true;

                for (String line : lines) {
                    if (!line.isBlank() && !line.stripLeading().startsWith(comment)) {
                        allCommented = false;
                        break;
                    }
                }

                StringBuilder result = new StringBuilder();

                for (int i = 0; i < lines.length; i++) {
                    String line = lines[i];

                    if (!line.isBlank()) {
                        if (allCommented) {
                            int marker = line.indexOf(comment);
                            line = line.substring(0, marker)
                                    + line.substring(marker + comment.length());
                            if (line.startsWith(" ")) {
                                line = line.substring(1);
                            }
                        } else {
                            int indent = line.length() - line.stripLeading().length();
                            line = line.substring(0, indent) + comment + " " + line.substring(indent);
                        }
                    }

                    result.append(line);
                    if (i < lines.length - 1) {
                        result.append("\n");
                    }
                }

                selected = result.toString();
            }

            text.replaceRange(selected, start, end);
            text.select(start, start + selected.length());

        } catch (BadLocationException err) {
            JOptionPane.showMessageDialog(null, "Could not toggle comment.");
        }
    }

    static void saveSettings(int fontSize, JCheckBoxMenuItem wordWrap) {
        settings.setProperty("indentSize", String.valueOf(indentSize));
        settings.setProperty("darkMode", String.valueOf(darkMode));
        settings.setProperty("fontSize", String.valueOf(fontSize));
        if (wordWrap != null) {
            settings.setProperty("wordWrap", String.valueOf(wordWrap.isSelected()));
        }

        StringBuilder recent = new StringBuilder();
        for (File file : recentFiles) {
            if (recent.length() > 0) recent.append("\n");
            recent.append(file.getAbsolutePath());
        }
        settings.setProperty("recentFiles", recent.toString());

        try (FileOutputStream output = new FileOutputStream(settingsFile)) {
            settings.store(output, "Qery settings");
        } catch (Exception ex) {
            System.err.println("Could not save Qery settings: " + ex.getMessage());
        }
    }
    
    static void selectMatch(int index) {
        if (matches.isEmpty()) return;
        index = (index + matches.size()) % matches.size();

        if (currentHighlight != null) {
            text.getHighlighter().removeHighlight(currentHighlight);
        }

        int start = matches.get(index);
        int end = start + findField.getText().length();
        text.getHighlighter().removeHighlight(normalHighlights.get(index));

        try {
            currentHighlight = text.getHighlighter().addHighlight(start, end, selectedPainter);
        } catch (BadLocationException e) {
            e.printStackTrace();
        }

        text.setCaretPosition(end);
        text.select(start, end);
        matchCount.setText((index + 1) + " of " + matches.size());
    }

    static void replaceCurrent() {
        if (matches.isEmpty()) return;

        int start = text.getSelectionStart();
        int end = text.getSelectionEnd();

        if (start == end) return;

        text.replaceSelection(replaceField.getText());
        updateSearch();
    }

    static void enableAutoClose() {
        text.addKeyListener(new java.awt.event.KeyAdapter() {
            @Override
            public void keyTyped(java.awt.event.KeyEvent e) {
                char ch = e.getKeyChar();

                String closing = switch (ch) {
                    case '(' -> ")";
                    case '[' -> "]";
                    case '{' -> "}";
                    case '"' -> "\"";
                    case '\'' -> "'";
                    default -> null;
                };

                if (closing != null) {
                    e.consume();

                    int start = text.getSelectionStart();
                    int end = text.getSelectionEnd();
                    String selected = text.getSelectedText();

                    if (selected == null) {
                        selected = "";
                    }

                    text.replaceSelection(ch + selected + closing);
                    text.setCaretPosition(start + 1 + selected.length());
                    return;
                }

                if (ch == ')' || ch == ']' || ch == '}' || ch == '"' || ch == '\'') {
                    int caret = text.getCaretPosition();

                    if (caret < text.getDocument().getLength() && text.getText().charAt(caret) == ch) {
                        e.consume();
                        text.setCaretPosition(caret + 1);
                    }
                }
            }
        });
    }

    static void replaceAll() {
        String word = findField.getText();
        if (word.isEmpty()) return;

        String content = text.getText();
        String replacement = replaceField.getText();
        StringBuilder result = new StringBuilder();
        int i = 0;

        while (i < content.length()) {
            if (i <= content.length() - word.length() && content.regionMatches(!matchCase.isSelected(), i, word, 0, word.length())) {
                result.append(replacement);
                i += word.length();
            } 
            else {
                result.append(content.charAt(i));
                i++;
            }
        }

        text.setText(result.toString());
        updateSearch();
    }

    static void updateWordCount() {
        String content = text.getText().trim();
        int count = content.isEmpty() ? 0 : content.split("\\s").length;
        wordCount.setText("Words: " + count);
    }
    static void applyTheme(JFrame frame) {
        Color background = darkMode
                ? new Color(30, 30, 30)
                : Color.WHITE;

        Color panel = darkMode
                ? new Color(37, 37, 38)
                : new Color(245, 245, 245);

        Color foreground = darkMode
                ? new Color(220, 220, 220)
                : Color.BLACK;

        Color button = darkMode
                ? new Color(55, 55, 55)
                : new Color(235, 235, 235);

        Color border = darkMode
                ? new Color(65, 65, 65)
                : new Color(210, 210, 210);

        applyThemeToComponent(frame, background, panel, foreground, button, border);

        frame.getContentPane().setBackground(background);
        frame.repaint();
    }

    static void applyThemeToComponent(
            Component component,
            Color background,
            Color panel,
            Color foreground,
            Color button,
            Color border) {

        if (component instanceof QeryEditor) {
            component.setBackground(background);
            component.setForeground(foreground);

            QeryEditor editor = (QeryEditor) component;
            editor.setCaretColor(foreground);
            editor.setSelectionColor(darkMode
                    ? new Color(65, 105, 160)
                    : Color.ORANGE);

        } 
        else if (component instanceof JTextComponent) {
            component.setBackground(darkMode ? button : Color.WHITE);
            component.setForeground(foreground);

            JTextComponent field = (JTextComponent) component;
            field.setCaretColor(foreground);
            field.setSelectionColor(darkMode
                    ? new Color(65, 105, 160)
                    : Color.ORANGE);

        } 
        else if (component instanceof JMenuBar || component instanceof JToolBar) {
            component.setBackground(panel);
            component.setForeground(foreground);

        } 
        else if (component instanceof JMenuItem || component instanceof AbstractButton) {
            component.setBackground(button);
            component.setForeground(foreground);

        } 
        else if (component instanceof JLabel) {
            component.setForeground(foreground);

        } 
        else if (component instanceof JScrollPane || component instanceof JViewport) {
            component.setBackground(background);
            component.setForeground(foreground);

        } 
        else if (component instanceof JPanel || component instanceof JMenu) {
            component.setBackground(panel);
            component.setForeground(foreground);

        } 
        else if (component instanceof JComponent) {
            component.setBackground(panel);
            component.setForeground(foreground);
        }

        if (component instanceof JComponent && !(component instanceof JViewport)) {
            ((JComponent) component).setBorder(BorderFactory.createLineBorder(border));
        }

        if (component instanceof Container) {
            for (Component child : ((Container) component).getComponents()) {
                applyThemeToComponent(child, background, panel, foreground, button, border);
            }
        }
    }
    static void showLogoReveal(JFrame frame, ImageIcon icon) {
        JDialog dialog = new JDialog(frame, "Qery Logo Reveal", false);
        dialog.setSize(360, 390);
        dialog.setLocationRelativeTo(frame);
        dialog.setResizable(false);

        JPanel panel = new JPanel(new BorderLayout());
        panel.setBackground(new Color(30, 30, 30));
        panel.setBorder(BorderFactory.createEmptyBorder(20, 20, 20, 20));

        double[] angle = {0};

        JPanel logoPanel = new JPanel() {
            {
                setOpaque(false);
            }
        
            @Override
            protected void paintComponent(Graphics g) {
                super.paintComponent(g);
            
                Graphics2D g2 = (Graphics2D) g.create();
            
                g2.setRenderingHint(
                        RenderingHints.KEY_INTERPOLATION,
                        RenderingHints.VALUE_INTERPOLATION_BICUBIC
                );
            
                int size = 180;
                int x = (getWidth() - size) / 2;
                int y = (getHeight() - size) / 2;
            
                g2.rotate(angle[0], getWidth() / 2.0, getHeight() / 2.0);
                g2.drawImage(icon.getImage(), x, y, size, size, this);
            
                g2.dispose();
            }
        };

        JLabel title = new JLabel("Q E R Y", SwingConstants.CENTER);
        title.setForeground(Color.WHITE);
        title.setFont(new Font("Arial", Font.BOLD, 25));

        JLabel subtitle = new JLabel("Made with curiosity.", SwingConstants.CENTER);
        subtitle.setForeground(Color.GRAY);
        subtitle.setFont(new Font("Arial", Font.PLAIN, 13));

        panel.add(logoPanel, BorderLayout.CENTER);

        JPanel textPanel = new JPanel(new GridLayout(2, 1, 0, 5));
        textPanel.setOpaque(false);
        textPanel.add(title);
        textPanel.add(subtitle);

        panel.add(textPanel, BorderLayout.SOUTH);

        Timer animation = new Timer(16, e -> {
            angle[0] += 0.025;
            logoPanel.repaint();
        });

        dialog.addWindowListener(new java.awt.event.WindowAdapter() {
            public void windowClosed(java.awt.event.WindowEvent e) {
                animation.stop();
            }
        });

        dialog.setContentPane(panel);
        dialog.setVisible(true);
        animation.start();
    }
}