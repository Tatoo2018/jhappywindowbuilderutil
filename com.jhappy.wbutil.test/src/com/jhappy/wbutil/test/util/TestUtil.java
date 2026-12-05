package com.jhappy.wbutil.test.util;

import static org.junit.jupiter.api.Assertions.*;

import java.io.ByteArrayInputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.List;

import org.eclipse.core.resources.IFile;
import org.eclipse.core.resources.IFolder;
import org.eclipse.core.resources.IProject;
import org.eclipse.core.resources.IResource;
import org.eclipse.core.resources.ProjectScope;
import org.eclipse.core.runtime.CoreException;
import org.eclipse.core.runtime.NullProgressMonitor;
import org.eclipse.jdt.core.ICompilationUnit;
import org.eclipse.jdt.core.JavaCore;
import org.eclipse.jdt.core.dom.AST;
import org.eclipse.jdt.core.dom.ASTParser;
import org.eclipse.jdt.core.dom.CompilationUnit;
import org.eclipse.jdt.ui.IWorkingCopyManager;
import org.eclipse.jdt.ui.JavaUI;
import org.eclipse.swt.widgets.Display;
import org.eclipse.ui.IEditorInput;
import org.eclipse.ui.IEditorPart;
import org.eclipse.ui.IFileEditorInput;
import org.eclipse.ui.IWorkbenchPage;
import org.eclipse.ui.IWorkbenchWindow;
import org.eclipse.ui.PlatformUI;
import org.eclipse.ui.ide.IDE;
import org.eclipse.ui.preferences.ScopedPreferenceStore;

import com.jhappy.wbutil.Activator;
import com.jhappy.wbutil.constants.PreferenceConstants;
import com.jhappy.wbutil.jdt.NonVisualBeanData;
import com.jhappy.wbutil.jdt.NonVisualBeanSorter;

/**
 * テスト用プラグイン内のリソースをワークスペースのプロジェクトにコピーするためのユーティリティ
 */
public class TestUtil {

	/**
	 * JUnitプラグインテストプロジェクトに存在するtestsrcfolderの内容を
	 * プロジェクトにコピーして、Non-visual Bean のソート／座標更新テストを実行
	 *
	 * @param bundleName
	 * @param project
	 * @param testsrcfolder コピー元のフォルダ
	 * @param samplefile1   コピーできたか確認するため、コピー対象のファイルパスを指定してください。
	 * @throws CoreException
	 * @throws IOException
	 */
	public static void doTest(String bundleName, IProject project, String testsrcfolder, String samplefile1)
			throws CoreException, IOException {

		TestResourceUtility.copyBundleResources(bundleName, testsrcfolder, project);

		IFile targetJavaFile = project.getFile(samplefile1);
		project.refreshLocal(IResource.DEPTH_INFINITE, null);
		assertTrue(targetJavaFile.exists(), "コピーされたファイルが存在すること");

			ScopedPreferenceStore prefStore = new ScopedPreferenceStore(
					new ProjectScope(project), Activator.PLUGIN_ID);

			try {
				// 期待する 30,140 と 30,175 になるように設定値をセット
				prefStore.setValue(PreferenceConstants.P_SORT_BY, PreferenceConstants.V_SORT_BY_NAME);
				prefStore.setValue(PreferenceConstants.P_START_X, 30);
				prefStore.setValue(PreferenceConstants.P_START_Y, 140);
				prefStore.setValue(PreferenceConstants.P_GAP_X, 190);
				prefStore.setValue(PreferenceConstants.P_GAP_Y, 35);
				prefStore.setValue(PreferenceConstants.P_ROWS, 10);

				IWorkbenchWindow window = PlatformUI.getWorkbench().getActiveWorkbenchWindow();
				IWorkbenchPage page = window.getActivePage();
				page.showView("org.eclipse.jdt.ui.PackageExplorer");

				IEditorPart editor = IDE.openEditor(page, targetJavaFile);
				assertNotNull(editor, "エディタが開けること");

				ICompilationUnit cu = getCompilationUnit(editor);
				assertNotNull(cu, "ただしくcompilationUnitが取得できること");

				// 変更前の座標を確認（55,411 と 171,531）
				CompilationUnit beforeCu = parseCompilationUnit(cu);
				List<NonVisualBeanData> beforeBeans = NonVisualBeanSorter.extractNonVisualBeansComment(beforeCu);
				dumpNonVisualBeans("BEFORE sort", beforeBeans);
				assertEquals(2, beforeBeans.size(), "変更前の nonvisual Bean が2件取得できること");
				assertTrue(beforeBeans.get(0).node.getJavadoc().toString().contains("location=55,411"),
						"1つ目の変更前 location が 55,411 であること");
				assertTrue(beforeBeans.get(1).node.getJavadoc().toString().contains("location=171,531"),
						"2つ目の変更前 location が 171,531 であること");

				// ソート＆座標更新を実行
				NonVisualBeanSorter.sort(cu);

				// 更新後の AST から切り替わった location を確認（30,140 と 30,175）
				CompilationUnit afterCu = parseCompilationUnit(cu);
				List<NonVisualBeanData> afterBeans = NonVisualBeanSorter.extractNonVisualBeansComment(afterCu);
				dumpNonVisualBeans("AFTER sort", afterBeans);
				assertEquals(2, afterBeans.size(), "更新後の nonvisual Bean が2件取得できること");
				assertTrue(afterBeans.get(0).node.getJavadoc().toString().contains("location=30,140"),
						"1つ目の location が 30,140 に切り替わっていること");
				assertTrue(afterBeans.get(1).node.getJavadoc().toString().contains("location=30,175"),
						"2つ目の location が 30,175 に切り替わっていること");

				long endTime = System.currentTimeMillis() + 2000;
				Display display = Display.getDefault();
				while (System.currentTimeMillis() < endTime) {
					if (!display.readAndDispatch()) {
						display.sleep();
					}
				}

				// 目視確認用待機のあとにエディタを閉じる
				if (page != null) {
					page.closeAllEditors(false);
				}
				while (!display.isDisposed() && display.readAndDispatch()) {
					// didClose などのUIイベントを処理
				}

			} catch (Exception e) {
				e.printStackTrace();
				fail("UI Test failed: " + e.getMessage());
			} finally {
				prefStore.setToDefault(PreferenceConstants.P_SORT_BY);
				prefStore.setToDefault(PreferenceConstants.P_START_X);
				prefStore.setToDefault(PreferenceConstants.P_START_Y);
				prefStore.setToDefault(PreferenceConstants.P_GAP_X);
				prefStore.setToDefault(PreferenceConstants.P_GAP_Y);
				prefStore.setToDefault(PreferenceConstants.P_ROWS);
			}
	
	}

	private static void dumpNonVisualBeans(String label, List<NonVisualBeanData> beans) {
		System.out.println("=== [" + label + "] count=" + beans.size() + " ===");
		for (int i = 0; i < beans.size(); i++) {
			NonVisualBeanData bean = beans.get(i);
			String typeName = (bean.node != null && bean.node.getType() != null)
					? bean.node.getType().toString()
					: "<unknown>";
			String javadocText = (bean.node != null && bean.node.getJavadoc() != null)
					? bean.node.getJavadoc().toString().replace("\r\n", "\\n").replace("\n", "\\n")
					: "<no javadoc>";
			System.out.println("  [" + i + "] fieldName=" + bean.fieldName
					+ ", type=" + typeName
					+ ", javadoc=" + javadocText);
		}
	}

	private static CompilationUnit parseCompilationUnit(ICompilationUnit cu) {
		ASTParser parser = ASTParser.newParser(AST.getJLSLatest());
		parser.setSource(cu);
		return (CompilationUnit) parser.createAST(null);
	}

	/**
	 * @param project
	 * @param path
	 * @param content
	 * @return
	 * @throws CoreException
	 */
	public static IFile createFile(IProject project, String path, String content) throws CoreException {
		IFile file = project.getFile(path);
		InputStream source = new ByteArrayInputStream(content.getBytes(StandardCharsets.UTF_8));

		if (file.exists()) {
			file.setContents(source, IResource.FORCE, new NullProgressMonitor());
		} else {
			file.create(source, IResource.NONE, new NullProgressMonitor());
		}
		return file;
	}

	/**
	 * @param project
	 * @param sourceNode
	 * @param targetPath
	 * @throws Exception
	 */
	public static void copyRecursive(IProject project, File sourceNode, String targetPath) throws Exception {
		if (sourceNode.isDirectory()) {
			createFolderRecursively(project, targetPath);
			for (File child : sourceNode.listFiles()) {
				copyRecursive(project, child, targetPath + "/" + child.getName());
			}
		} else {
			try (InputStream is = new FileInputStream(sourceNode)) {
				byte[] bytes = is.readAllBytes();
				createFile(project, targetPath, new String(bytes, StandardCharsets.UTF_8));
			}
		}
	}

	public static ICompilationUnit getCompilationUnit(IEditorPart editor) {
		if (editor == null) {
			return null;
		}
		IEditorInput input = editor.getEditorInput();
		if (input == null) {
			return null;
		}

		// 1. まず WorkingCopyManager から取得（未保存の変更も反映される）
		IWorkingCopyManager manager = JavaUI.getWorkingCopyManager();
		if (manager != null) {
			ICompilationUnit wc = manager.getWorkingCopy(input);
			if (wc != null) {
				return wc;
			}
		}

		// 2. フォールバック：IFileEditorInput / IFile から生成
		IFile file = input.getAdapter(IFile.class);
		if (file == null && input instanceof IFileEditorInput fileEditorInput) {
			file = fileEditorInput.getFile();
		}
		if (file != null) {
			return JavaCore.createCompilationUnitFrom(file);
		}

		return null;
	}

	/**
	 * @param project
	 * @param folderPath
	 * @return
	 * @throws CoreException
	 */
	public static IFolder createFolderRecursively(IProject project, String folderPath) throws CoreException {
		String[] segments = folderPath.split("/");
		IFolder currentFolder = null;
		for (String segment : segments) {
			if (currentFolder == null) {
				currentFolder = project.getFolder(segment);
			} else {
				currentFolder = currentFolder.getFolder(segment);
			}
			if (!currentFolder.exists()) {
				currentFolder.create(true, true, new NullProgressMonitor());
			}
		}
		return currentFolder;
	}
}