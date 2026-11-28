package org.assistant.editor.jcef;

import javax.swing.*;

public class Demo extends JFrame {

	public Demo() {
		setTitle("Hello World");
		setSize(400, 300);
		setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
		setLocationRelativeTo(null);

		JcefMonacoEditor jcefMonacoEditor = new JcefMonacoEditor();
		add(jcefMonacoEditor);
	}
	public static void main(String[] args) {
		System.out.println("Hello World!");
		new Demo().setVisible(true);
	}
}
