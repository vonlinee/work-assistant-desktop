package org.assistant;

import org.assistant.editor.jcef.JcefMonacoEditor;

import javax.swing.*;

public class Frame extends JFrame {

	public Frame() {
		setTitle("Hello World");
		setSize(400, 300);
		setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
		setLocationRelativeTo(null);

		JcefMonacoEditor jcefMonacoEditor = new JcefMonacoEditor();
		add(jcefMonacoEditor);
	}
	public static void main(String[] args) {
		System.out.println("Hello World!");
		new Frame().setVisible(true);
	}
}
