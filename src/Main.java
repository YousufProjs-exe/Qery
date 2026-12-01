import javax.swing.*;
import javax.swing.undo.*;
import javax.swing.event.*;
import javax.swing.text.*;
import java.awt.*;
import java.util.ArrayList;
import java.util.concurrent.Flow;
import java.io.*;
import java.nio.file.*;
import java.awt.event.ActionEvent;

class QeryEditor extends JTextPane {
    private boolean formattingMarkdown = false;
    private final ArrayList<int[]> markdownMarkers = new ArrayList<>();
    private int shownMarker = -1;

    public QeryEditor() {
        addCaretListener(e -> {
            if (formattingMarkdown) return;

            int caret = e.getDot();
            int markerToShow = -1;

            for (int i = 0; i < markdownMarkers.size(); i++) {
                int[] marker = markdownMarkers.get(i);

                if ((caret >= marker[0] && caret <= marker[1])
                        || (caret >= marker[2] && caret <= marker[3])) {
                    markerToShow = i;
                    break;
                }
            }

            if (markerToShow != shownMarker) {
                shownMarker = markerToShow;
                SwingUtilities.invokeLater(this::updateMarkdownStyle);
            }
        });
    }

    public boolean isFormattingMarkdown() {
        return formattingMarkdown;
    }

    public void updateMarkdownStyle() {
        if (formattingMarkdown) return;

        StyledDocument document = getStyledDocument();
        String content = getText();

        formattingMarkdown = true;

        try {
            markdownMarkers.clear();

            SimpleAttributeSet base = new SimpleAttributeSet();
            StyleConstants.setFontFamily(base, getFont().getFamily());
            StyleConstants.setFontSize(base, getFont().getSize());
            StyleConstants.setForeground(base, getForeground());
            StyleConstants.setBold(base, false);
            StyleConstants.setItalic(base, false);
            StyleConstants.setUnderline(base, false);
            StyleConstants.setStrikeThrough(base, false);

            document.setCharacterAttributes(0, document.getLength(), base, true);

            if (content.isEmpty()) {
                shownMarker = -1;
                return;
            }

            java.util.regex.Matcher headingMatcher =
                    java.util.regex.Pattern.compile("(?m)^(#{1,6})[ \\t]+([^\\n]+)$")
                            .matcher(content);

            while (headingMatcher.find()) {
                int level = headingMatcher.group(1).length();
                int markerStart = headingMatcher.start(1);
                int markerEnd = headingMatcher.end(1);
                int textStart = headingMatcher.start(2);
                int textLength = headingMatcher.group(2).length();

                SimpleAttributeSet style = new SimpleAttributeSet();
                StyleConstants.setBold(style, true);
                StyleConstants.setFontSize(style,
                        Math.max(getFont().getSize(), getFont().getSize() + (7 - level) * 2));

                document.setCharacterAttributes(textStart, textLength, style, false);
                hideMarkdownMarker(markerStart, markerEnd, markerEnd, markerEnd);
            }

            java.util.regex.Matcher boldMatcher =
                    java.util.regex.Pattern.compile("(?<!\\*)\\*\\*(.+?)\\*\\*(?!\\*)")
                            .matcher(content);

            while (boldMatcher.find()) {
                SimpleAttributeSet style = new SimpleAttributeSet();
                StyleConstants.setBold(style, true);

                document.setCharacterAttributes(
                        boldMatcher.start(1), boldMatcher.group(1).length(), style, false);

                hideMarkdownMarker(
                        boldMatcher.start(), boldMatcher.start(1),
                        boldMatcher.end(1), boldMatcher.end());
            }

            java.util.regex.Matcher italicMatcher =
                    java.util.regex.Pattern.compile("(?<!\\*)\\*([^*\\n]+)\\*(?!\\*)")
                            .matcher(content);

            while (italicMatcher.find()) {
                SimpleAttributeSet style = new SimpleAttributeSet();
                StyleConstants.setItalic(style, true);

                document.setCharacterAttributes(
                        italicMatcher.start(1), italicMatcher.group(1).length(), style, false);

                hideMarkdownMarker(
                        italicMatcher.start(), italicMatcher.start(1),
                        italicMatcher.end(1), italicMatcher.end());
            }

            java.util.regex.Matcher strikeMatcher =
                    java.util.regex.Pattern.compile("~~(.+?)~~").matcher(content);

            while (strikeMatcher.find()) {
                SimpleAttributeSet style = new SimpleAttributeSet();
                StyleConstants.setStrikeThrough(style, true);

                document.setCharacterAttributes(
                        strikeMatcher.start(1), strikeMatcher.group(1).length(), style, false);

                hideMarkdownMarker(
                        strikeMatcher.start(), strikeMatcher.start(1),
                        strikeMatcher.end(1), strikeMatcher.end());
            }

            java.util.regex.Matcher linkMatcher =
                    java.util.regex.Pattern.compile("\\[([^\\]\\n]+)\\]\\(([^)\\n]+)\\)")
                            .matcher(content);

            while (linkMatcher.find()) {
                SimpleAttributeSet style = new SimpleAttributeSet();
                StyleConstants.setForeground(style, new Color(35, 105, 190));
                StyleConstants.setUnderline(style, true);

                document.setCharacterAttributes(
                        linkMatcher.start(1), linkMatcher.group(1).length(), style, false);

                hideMarkdownMarker(
                        linkMatcher.start(), linkMatcher.start(1),
                        linkMatcher.end(1), linkMatcher.end());
            }

            int caretPosition = getCaretPosition();
            shownMarker = -1;

            for (int i = 0; i < markdownMarkers.size(); i++) {
                int[] marker = markdownMarkers.get(i);

                if ((caretPosition >= marker[0] && caretPosition <= marker[1])
                        || (caretPosition >= marker[2] && caretPosition <= marker[3])) {
                    shownMarker = i;
                    break;
                }
            }

            Color background = getBackground();

            for (int i = 0; i < markdownMarkers.size(); i++) {
                if (i == shownMarker) continue;

                int[] marker = markdownMarkers.get(i);

                SimpleAttributeSet hidden = new SimpleAttributeSet();
                StyleConstants.setForeground(hidden, background);
                StyleConstants.setFontSize(hidden, 1);

                if (marker[1] > marker[0]) {
                    document.setCharacterAttributes(
                            marker[0], marker[1] - marker[0], hidden, false);
                }

                if (marker[3] > marker[2]) {
                    document.setCharacterAttributes(
                            marker[2], marker[3] - marker[2], hidden, false);
                }
            }
        } finally {
            formattingMarkdown = false;
        }
    }

    private void hideMarkdownMarker(
            int openingStart, int openingEnd, int closingStart, int closingEnd) {
        markdownMarkers.add(
                new int[] {openingStart, openingEnd, closingStart, closingEnd});
    }

    public int getLineCount() {
        String content = getText();
        int count = 1;

        for (int i = 0; i < content.length(); i++) {
            if (content.charAt(i) == '\n') count++;
        }

        return count;
    }

    public int getLineOfOffset(int offset) throws BadLocationException {
        if (offset < 0 || offset > getDocument().getLength()) {
            throw new BadLocationException("Invalid offset", offset);
        }

        String content = getText(0, offset);
        int line = 0;

        for (int i = 0; i < content.length(); i++) {
            if (content.charAt(i) == '\n') line++;
        }

        return line;
    }

    public int getLineStartOffset(int line) throws BadLocationException {
        if (line < 0) throw new BadLocationException("Invalid line", line);

        String content = getText();

        if (line == 0) return 0;

        int currentLine = 0;

        for (int i = 0; i < content.length(); i++) {
            if (content.charAt(i) == '\n') {
                currentLine++;

                if (currentLine == line) return i + 1;
            }
        }

        throw new BadLocationException("Invalid line", line);
    }

    public int getLineEndOffset(int line) throws BadLocationException {
        int start = getLineStartOffset(line);
        String content = getText();

        for (int i = start; i < content.length(); i++) {
            if (content.charAt(i) == '\n') return i + 1;
        }

        return content.length();
    }

    public void replaceRange(String replacement, int start, int end) {
        try {
            Document document = getDocument();
            document.remove(start, end - start);
            document.insertString(start, replacement, null);
        } catch (BadLocationException e) {
            throw new IllegalArgumentException(e);
        }
    }

    public void insert(String value, int position) {
        try {
            getDocument().insertString(position, value, null);
        } catch (BadLocationException e) {
            throw new IllegalArgumentException(e);
        }
    }

    public void setLineWrap(boolean wrap) {
    }

    public void setWrapStyleWord(boolean wrap) {
    }
}

public class Main {
    static File currentFile;
    static QeryEditor text = new QeryEditor();
    static JTextArea lines = new JTextArea("1");
    static int defaultFontSize = text.getFont().getSize();
    static boolean changed = false;
    static UndoManager undoManager = new UndoManager();
    static JTextField findField = new JTextField(18);
    static JTextField replaceField = new JTextField(18);
    static JLabel matchCount = new JLabel("0 of 0");
    static ArrayList<Integer> matches = new ArrayList<>();
    static ArrayList<Object> normalHighlights = new ArrayList<>();
    static ArrayList<File> recentFiles = new ArrayList<>();
    static JLabel wordCount = new JLabel("Words: 0");
    static Object currentHighlight;
    static Highlighter.HighlightPainter normalPainter = new DefaultHighlighter.DefaultHighlightPainter(Color.YELLOW);
    static Highlighter.HighlightPainter selectedPainter = new DefaultHighlighter.DefaultHighlightPainter(Color.ORANGE);

    public static void main(String args[]) {
        // Menu and all
        JFrame frame = new JFrame("Qery");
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
        JMenuItem goToLine = new JMenuItem("Go to Line");
        // JMenuItem preview = new JMenuItem("Go Live");

        JPanel searchPanel = new JPanel(new FlowLayout(FlowLayout.LEFT));
        JPanel markdownToolbar = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 4));
        JButton heading = new JButton("H1");
        JButton list = new JButton("List");
        JButton bold = new JButton("\uD835\uDC01");
        JButton italic = new JButton("\uD835\uDC3C");
        JButton strike = new JButton("S\u0336");
        JButton link = new JButton("\uD83D\uDD17");
        JButton table = new JButton("Table");

        JPanel statusPanel = new JPanel(new BorderLayout());
        JPanel statusRight = new JPanel(new FlowLayout(FlowLayout.RIGHT, 5, 0));
        JPanel editorPanel = new JPanel(new BorderLayout());
        // JPanel searchPanel = new JPanel(new FlowLayout(FlowLayout.LEFT));
        JLabel findLabel = new JLabel("Find:");
        JLabel replaceLabel = new JLabel("Replace:");
        JLabel status = new JLabel("Ln 1, Col 1");
        JLabel characterCount = new JLabel("    Characters: 0");
        JComboBox<String> languageSelector = new JComboBox<>(new String[] {
            "Auto Detect", "Plain Text", "Markdown List", "HTML", "CSS",
            "JavaScript", "JAVA", "Python", "C", "C++", "C#", "RUST"
        });
        JButton preview = new JButton("Go Live");
        JButton previous = new JButton("\u2191");
        JButton next = new JButton("\u2193");
        JButton replaceOne = new JButton("Replace");
        JButton replaceEvery = new JButton("Replace All");
        JButton closeSearch = new JButton("X");
        JCheckBoxMenuItem wordWrap = new JCheckBoxMenuItem("Word Wrap");

        // Shortcuts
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
        // increaseFont.setAccelerator(KeyStroke.getKeyStroke("ctrl shift ="));
        increaseFont.setAccelerator(KeyStroke.getKeyStroke("ctrl +"));
        decreaseFont.setAccelerator(KeyStroke.getKeyStroke("ctrl -"));
        // recentMenu.setAccelerator(KeyStroke.getKeyStroke("ctrl r"));
        languageSelector.setSelectedItem("Plain Text");
        resetFont.setAccelerator(KeyStroke.getKeyStroke("ctrl 0"));
        exit.setAccelerator(KeyStroke.getKeyStroke("ctrl Q"));
        text.getInputMap().put(KeyStroke.getKeyStroke("F5"), "insertDateTime");
        text.getInputMap(JComponent.WHEN_FOCUSED).put(KeyStroke.getKeyStroke("shift ENTER"), "newLine");
        text.getInputMap(JComponent.WHEN_FOCUSED).put(KeyStroke.getKeyStroke("ENTER"), "autoIndent");
        frame.getRootPane().getInputMap(JComponent.WHEN_IN_FOCUSED_WINDOW).put(KeyStroke.getKeyStroke("F3"), "findNext");
        frame.getRootPane().getInputMap(JComponent.WHEN_IN_FOCUSED_WINDOW).put(KeyStroke.getKeyStroke("shift F3"), "findPrevious");
        text.getInputMap(JComponent.WHEN_FOCUSED).put(KeyStroke.getKeyStroke("control D"), "duplicateLine");
        text.getInputMap(JComponent.WHEN_FOCUSED).put(KeyStroke.getKeyStroke("TAB"), "indent");
        text.getInputMap(JComponent.WHEN_FOCUSED).put(KeyStroke.getKeyStroke("shift TAB"), "outdent");
        text.getInputMap(JComponent.WHEN_FOCUSED).put(KeyStroke.getKeyStroke("control SLASH"), "toggleComment");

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
            if (!text.isFormattingMarkdown()) undoManager.addEdit(e.getEdit());
        });
        text.getDocument().addDocumentListener(new DocumentListener() {
            public void insertUpdate(DocumentEvent e) {
                changed = true;
                updateTitle(frame);
                SwingUtilities.invokeLater(text::updateMarkdownStyle);
            }

            public void removeUpdate(DocumentEvent e) {
                changed = true;
                updateTitle(frame);
                SwingUtilities.invokeLater(text::updateMarkdownStyle);
            }

            public void changedUpdate(DocumentEvent e) {
                if (text.isFormattingMarkdown()) return;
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
                String dateTime = java.time.LocalDateTime.now()
                    // .format(java.time.format.DateTimeFormatter.ofPattern("HH:mm dd-MM-yyyy"));
                    .format(java.time.format.DateTimeFormatter.ofPattern("hh:mm a dd-MM-yyyy"));
                text.replaceSelection(dateTime);
            }
        });
        text.getActionMap().put("autoIndent", new AbstractAction() {
            public void actionPerformed(ActionEvent e) {
                autoIndent(languageSelector);
            }
        });
        selectAll.addActionListener(e -> text.selectAll());

        heading.addActionListener(e -> insertLinePrefix("# "));
        list.addActionListener(e -> insertLinePrefix("- "));
        bold.addActionListener(e -> wrapSelection("**", "**"));
        italic.addActionListener(e -> wrapSelection("*", "*"));
        strike.addActionListener(e -> wrapSelection("~~", "~~"));
        link.addActionListener(e -> insertLink());
        table.addActionListener(e -> insertTable());

        text.getActionMap().put("toggleComment", new AbstractAction() {
            public void actionPerformed(ActionEvent e) {
                toggleComment(languageSelector);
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

        increaseFont.addActionListener(e -> {
            if (fontSize[0] < 48) {
                fontSize[0]++;
                text.setFont(text.getFont().deriveFont((float) fontSize[0]));
                lines.setFont(text.getFont());
            }
        });
        decreaseFont.addActionListener(e -> {
            if (fontSize[0] > 8) {
                fontSize[0]--;
                text.setFont(text.getFont().deriveFont((float) fontSize[0]));
                lines.setFont(text.getFont());
            }
        });
        resetFont.addActionListener(e -> {
            fontSize[0] = defaultFontSize;
            text.setFont(text.getFont().deriveFont((float) fontSize[0]));
            lines.setFont(text.getFont());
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
                    addRecentFile(recentMenu, currentFile, frame, languageSelector);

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
            if (confirm(frame)) frame.dispose();
        });
        preview.addActionListener(e -> {
            if (currentFile == null || changed) {
                save(frame, languageSelector);
            }
            if (currentFile == null || changed) return;
            if (!currentFile.getName().toLowerCase().endsWith(".html")
                    && !currentFile.getName().toLowerCase().endsWith(".html")) {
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
        // file.add(preview);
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
        view.add(wordWrap);

        bar.add(file);
        bar.add(edit);
        bar.add(view);

        markdownToolbar.add(heading);
        markdownToolbar.add(list);
        markdownToolbar.add(bold);
        markdownToolbar.add(italic);
        markdownToolbar.add(strike);
        markdownToolbar.add(link);
        markdownToolbar.add(table);

        frame.setJMenuBar(bar);
        statusPanel.add(status, BorderLayout.WEST);
        statusPanel.add(characterCount, BorderLayout.CENTER);
        statusPanel.add(languageSelector, BorderLayout.EAST);
        statusRight.add(preview);
        statusRight.add(wordCount);
        statusRight.add(languageSelector);
        statusPanel.add(statusRight, BorderLayout.EAST);
        frame.add(statusPanel, BorderLayout.SOUTH);
        lines.setText("1");
        lines.setBackground(text.getBackground());
        lines.setForeground(Color.GRAY);
        lines.setEditable(false);
        lines.setFocusable(false);
        lines.setBorder(BorderFactory.createEmptyBorder(0, 0, 0, 10));
        text.setMargin(new Insets(0, 5, 0, 0));

        text.getDocument().addDocumentListener(new DocumentListener() {
            public void insertUpdate(DocumentEvent e) {
                updateLines();
                updateSearch();
                characterCount.setText("    Character: " + text.getText().length());
                updateWordCount();
            }

            public void removeUpdate(DocumentEvent e) {
                updateLines();
                updateSearch();
                characterCount.setText("    Character: " + text.getText().length());
                updateWordCount();
            }

            public void changedUpdate(DocumentEvent e) {
                if (text.isFormattingMarkdown()) return;
                updateLines();
                updateSearch();
                characterCount.setText("    Character: " + text.getText().length());
                updateWordCount();
            }

            void updateLines() {
                StringBuilder numbers = new StringBuilder();
                for (int i = 1; i <= text.getLineCount(); i++) {
                    numbers.append(i).append("\n");
                }
                lines.setText(numbers.toString());
            }
        });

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
        text.getInputMap(JComponent.WHEN_FOCUSED).put(KeyStroke.getKeyStroke("shift ENTER"), "newLine");
        text.getActionMap().put("newLine", new AbstractAction() {
            public void actionPerformed(java.awt.event.ActionEvent e) {
                text.replaceSelection("\n");
            }
        });

        JScrollPane scroll = new JScrollPane(text);
        scroll.setRowHeaderView(lines);

        editorPanel.add(markdownToolbar, BorderLayout.NORTH);
        editorPanel.add(scroll, BorderLayout.CENTER);
        frame.add(editorPanel, BorderLayout.CENTER);

        searchPanel.add(findLabel);
        searchPanel.add(findField);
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
        frame.setSize(900, 600);
        frame.setDefaultCloseOperation(JFrame.DO_NOTHING_ON_CLOSE);
        frame.addWindowListener(new java.awt.event.WindowAdapter() {
            public void windowClosing(java.awt.event.WindowEvent e) {
                if (confirm(frame)) frame.dispose();
            }
        });
        updateTitle(frame);
        frame.setLocationRelativeTo(null);
        frame.setVisible(true);
    }

    static void addRecentFile(JMenu recentMenu, File file, JFrame frame, JComboBox<String> languageSelector) {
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
                    addRecentFile(recentMenu, recentFile, frame, languageSelector);
                } catch (Exception ex) {
                    JOptionPane.showMessageDialog(frame, "Could not open file");
                }
            });

            recentMenu.add(item);
        }
    }

    static void wrapSelection(String before, String after) {
        int start = text.getSelectionStart();
        int end = text.getSelectionEnd();
        String selected = text.getText().substring(start, end);

        if (start == end) {
            text.replaceRange(before + after, start, end);
            text.setCaretPosition(start + before.length());
        } else if (selected.startsWith(before) && selected.endsWith(after)
                && selected.length() >= before.length() + after.length()) {
            String unwrapped = selected.substring(before.length(), selected.length() - after.length());
            text.replaceRange(unwrapped, start, end);
            text.select(start, start + unwrapped.length());
        } else {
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
            text.replaceRange("[](url)", start, end);
            text.setCaretPosition(start + 1);
        } else {
            String linkText = "[" + selected + "](url)";
            text.replaceRange(linkText, start, end);
            text.setCaretPosition(start + linkText.length() - 4);
            text.moveCaretPosition(start + 1 + selected.length());
        }

        text.requestFocusInWindow();
    }

    static void insertTable() {
        String template = "| Column 1 | Column 2 |\n| --- | --- |\n| Value 1 | Value 2 |";
        int start = text.getSelectionStart();
        int end = text.getSelectionEnd();

        text.replaceRange(template, start, end);
        text.setCaretPosition(start + template.indexOf("Value 1"));
        text.requestFocusInWindow();
    }

    static void insertLinePrefix(String prefix) {
        int selectionStart = text.getSelectionStart();
        int selectionEnd = text.getSelectionEnd();

        try {
            int startLine = text.getLineOfOffset(selectionStart);
            int endLine = text.getLineOfOffset(selectionEnd);

            if (selectionEnd > selectionStart
                    && selectionEnd == text.getLineStartOffset(endLine)) {
                endLine--;
            }

            int start = text.getLineStartOffset(startLine);
            int end = text.getLineEndOffset(endLine);
            String selected = text.getText(start, end - start);
            String[] lineArray = selected.split("\n", -1);

            boolean removePrefix = true;

            for (String line : lineArray) {
                if (!line.isBlank() && !line.stripLeading().startsWith(prefix)) {
                    removePrefix = false;
                    break;
                }
            }

            StringBuilder result = new StringBuilder();

            for (int i = 0; i < lineArray.length; i++) {
                String line = lineArray[i];

                if (!line.isBlank()) {
                    if (removePrefix) {
                        int indent = line.length() - line.stripLeading().length();
                        line = line.substring(0, indent)
                                + line.substring(indent + prefix.length());
                    } else {
                        int indent = line.length() - line.stripLeading().length();
                        line = line.substring(0, indent) + prefix + line.substring(indent);
                    }
                }

                result.append(line);

                if (i < lineArray.length - 1) {
                    result.append("\n");
                }
            }

            String formatted = result.toString();
            text.replaceRange(formatted, start, end);

            if (selectionStart == selectionEnd) {
                text.setCaretPosition(Math.min(start + formatted.length(), text.getDocument().getLength()));
            } else {
                text.select(start, start + formatted.length());
            }

        } catch (BadLocationException ex) {
            JOptionPane.showMessageDialog(null, "Couldnt Format fahh");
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
                } else {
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

        int result = JOptionPane.showConfirmDialog(
            frame,
            "You have unsaved changes. Continue?",
            "Qery",
            JOptionPane.YES_NO_OPTION
        );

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

    static void changeIndent(boolean outdent, JComboBox<String> languageSelector) {
        String language = (String) languageSelector.getSelectedItem();

        if (language == null || language.equals("Plain Text") || language.equals("Auto Detect")) {
            if (!outdent) text.replaceSelection("\t");
            return;
        }

        int indentSize = language.equals("Markdown List") ? 2 : 4;
        String indent = " ".repeat(indentSize);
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
            String content = text.getText(start, end - start);
            String[] lineArray = content.split("\n", -1);
            StringBuilder result = new StringBuilder();

            for (int i = 0; i < lineArray.length; i++) {
                String line = lineArray[i];

                if (outdent) {
                    if (line.startsWith("\t")) {
                        line = line.substring(1);
                    } else {
                        int spaces = 0;

                        while (spaces < indentSize && spaces < line.length()
                                && line.charAt(spaces) == ' ') {
                            spaces++;
                        }

                        line = line.substring(spaces);
                    }
                } else {
                    line = indent + line;
                }

                result.append(line);

                if (i < lineArray.length - 1) {
                    result.append("\n");
                }
            }

            text.replaceRange(result.toString(), start, end);

            if (selectionStart == selectionEnd) {
                text.setCaretPosition(start + result.length());
            } else {
                int newEnd = start + result.length();
                text.select(start, newEnd);
            }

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
            if (content.regionMatches(true, i, word, 0, word.length())) {
                matches.add(i);
                try {
                    normalHighlights.add(highlighter.addHighlight(i, i + word.length(), normalPainter));
                } catch (BadLocationException e) {
                    e.printStackTrace();
                }
                i += word.length() - 1;
            }
        }

        if (matches.isEmpty()) {
            matchCount.setText("0 of 0");
        } else {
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
        } else if ("Python".equals(language)) {
            comment = "#";
        } else if ("HTML".equals(language)) {
            comment = "<!--";
            html = true;
        } else {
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

        } catch (BadLocationException ex) {
            JOptionPane.showMessageDialog(null, "Could not toggle comment.");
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
            if (i <= content.length() - word.length()
                    && content.regionMatches(true, i, word, 0, word.length())) {
                result.append(replacement);
                i += word.length();
            } else {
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
}
