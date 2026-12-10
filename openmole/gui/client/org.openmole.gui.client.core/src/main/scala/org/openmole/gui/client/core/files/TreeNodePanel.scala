package org.openmole.gui.client.core.files

import org.openmole.gui.client.core.CoreUtils
import org.openmole.gui.client.core.Waiter.*
import org.openmole.gui.shared.data.*
import org.openmole.gui.client.ext.*
import org.openmole.gui.client.tool.bootstrapnative.bsn.*
import org.openmole.gui.client.tool.Tools.*
import org.scalajs.dom.raw.*
import org.openmole.gui.client.core.*
import org.openmole.gui.client.ext.*

import scala.concurrent.ExecutionContext.Implicits.global
import TreeNode.*
import com.raquo.laminar.api.L.*
import com.raquo.laminar.nodes.ReactiveElement
import org.openmole.gui.client.core.files.FileToolBox.{glyphItemize, iconAction}
import org.openmole.gui.client.ext.FileManager
import org.openmole.gui.client.tool.OMTags
import org.openmole.gui.shared.api.*
import org.openmole.gui.shared.data.GitStatus.{Conflicting, Modified, Untracked}

import scala.collection.immutable.ArraySeq
import org.openmole.gui.client.core.files.TabContent.TabData
import io.github.nguyenyou.webawesome.laminar.*
import org.scalajs.dom.html

/*
 * Copyright (C) 16/04/15 // mathieu.leclaire@openmole.org
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU Affero General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU Affero General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program.  If not, see <http://www.gnu.org/licenses/>.
 */

object TreeNodePanel:
  enum MultiTool:
    case On, PendingOperation, Off, Git

//  extension (p: TreeNodePanel)
//    def refresh = p.refresh

class TreeNodePanel:
  panel =>

  import TreeNodePanel.MultiTool
  import TreeNodePanel.MultiTool.*

  val treeNodeManager: TreeNodeManager = new TreeNodeManager
  val treeWarning = Var(true)
  val draggedNode: Var[Option[SafePath]] = Var(None)
  val update: Var[Long] = Var(0)
  val commitable: Var[Seq[String]] = Var(Seq())
  val addable: Var[Seq[String]] = Var(Seq())
  val gitFolder: Var[Boolean] = Var(false)

  def refresh = update.update(_ + 1)

  val fileToolBar = new FileToolBar(this, treeNodeManager)

  // New file tool
  val plusFile = Var(false)
  val focused = Var(false)
  val newNode = Var("")
  val openFileTree = Var(true)

  def newNodeInput(using api: ServerAPI, basePath: BasePath, panels: Panels) =
    Input(
      _.width <-- focused.signal.map {
        case true => "200px"
        case false => "120px"
      },
      _.value <-- newNode.signal.changes,
      _.focus <-- focused.signal.changes,
      _.transition := "width 0.2s ease",
      _.onFocus.mapTo(true) --> focused,
      _.onBlur.mapTo(false) --> focused,
      _.placeholder <-- directoryToggle.toggled.signal.map { d => if d then "New folder" else "New file" },
      _.slots.end(child <-- focused.signal.map(f => if f then uploadButton else div())),
      _.onInput.mapToValue --> newNode,
      _.onKeyDown
        .filter(_.key == "Enter")
        .preventDefault --> { _ =>
        if (newNode.now() != "")
          createNewNode(newNode.now())
          newNode.set("")
          plusFile.set(false)
      },
      _.marginLeft := "20px"
    )()

  lazy val directoryToggle =
    object FileType
    val folder = ToggleState("Folder", "btn purple-button", () => {})
    val file = ToggleState("File", "btn purple-button", () => {})
    toggle(folder, false, file, () => focused.set(true))

  def createNewNode(newFile: String)(using api: ServerAPI, basePath: BasePath, panels: Panels) =
    val currentDirNode = treeNodeManager.directory
    directoryToggle.toggled.now() match
      case true => CoreUtils.createFile(currentDirNode.now(), newFile, directory = true).map(_ => refresh)
      case false => CoreUtils.createFile(currentDirNode.now(), newFile).map(_ => refresh)

  //Upload tool
  val transferring: Var[ProcessState] = Var(Processed())

  def uploadButton(using api: ServerAPI, basePath: BasePath, panels: Panels): HtmlElement =
    val ipt: Input =
      input(
        `type` := "file",
        display.none,
        multiple := true,
        ClientUtil.webkitdirectory <-- directoryToggle.toggled.signal
      )

    ipt.ref.addEventListener(
      "change",
      (e: org.scalajs.dom.Event) => {
        val current = treeNodeManager.directory.now()

        api.upload(
          ipt.ref.files.toSeq.map { f =>
            f -> (current / f.name)
          },
          (p: ProcessState) => transferring.set(p)
        ).map { _ =>
          ipt.ref.value = ""
          plusFile.set(false)
          refresh
        }
      }
    )

    div(
      ipt,
      Icon(
        _.name := "cloud-arrow-up",
        _.cursor.pointer,
        _.onClick --> { _ =>
          ipt.ref.click()
        }
      )()
    )

  def createFileTool(using api: ServerAPI, basePath: BasePath, panels: Panels) =
    div(flexRow, alignItems.center, height := "70px", color.white,
      directoryToggle.element,
      newNodeInput,
      transferring.withTransferWaiter("white") {
        _ =>
          div()
      }
    )

  val confirmationDiv: Var[Option[Div]] = Var(None)

  def info(text: String): Div =
    div(
      fileActions,
      text,
      button(cls := "btn white-button", "OK", marginLeft := "10", onClick --> {
        _ =>
          closeMultiTool
      })
    )

  def confirmation(text: String, okText: String, todo: () => Unit): Div =
    confirmationWithMessage(div(text, width := "50%", margin := "10px"), okText, todo)

  def confirmationWithMessage(message: ReactiveElement[_], okText: String, todo: () => Unit): Div =
    div(
      fileActions,
      message,
      ButtonGroup(_.label := "OMSControl")(
        Button(_.appearance.outlined, _.variant.neutral, _.cls := "buttonWhite", _.onClick --> { _ => closeMultiTool })("Cancel"),
        Button(_.variant.danger, _.onClick --> { _ => todo() })(okText)
      )
    )

  def archiveFiles(sp: Seq[SafePath]) =
    multiTool.set(Off)
    if (!sp.isEmpty)
      org.scalajs.dom.window.open(
        url = downloadFiles(sp, name = Some(s"${sp.head.nameWithoutExtension}")),
        target = "_blank"
      )

  def copyFiles(selectedFiles: Seq[SafePath], target: SafePath)(using api: ServerAPI, basePath: BasePath) =
    def toTarget(target: SafePath)(p: SafePath) = p -> (target ++ p.name)

    api.copyFiles(selectedFiles.map(toTarget(target)), overwrite = false).foreach: existing =>
      if existing.isEmpty
      then
        refresh
        closeMultiTool
      else
        confirmationDiv.set:
          Some:
            confirmation(s"${existing.size} files have already the same name. Overwrite them?", "Overwrite", () =>
              api.copyFiles(selectedFiles.map(toTarget(target)), overwrite = true).foreach: b =>
                refresh
                closeMultiTool
            )


  def moveFiles(selectedFiles: Seq[SafePath], target: SafePath)(using api: ServerAPI, basePath: BasePath, panels: Panels) =
    def toTarget(target: SafePath)(p: SafePath) = p -> (target ++ p.name)

    def afterMove =
      refresh
      closeMultiTool
      panels.tabContent.closeNonExstingFiles

    api.move(selectedFiles.map(toTarget(target)), overwrite = false).foreach: existing =>
      if existing.isEmpty
      then afterMove
      else
        confirmationDiv.set:
          Some:
            confirmation(s"${existing.size} files have already the same name. Overwrite them?", "Overwrite", () =>
              api.move(selectedFiles.map(toTarget(target)), overwrite = true).foreach: _ =>
                afterMove
            )


  def copy(move: Boolean)(using api: ServerAPI, basePath: BasePath, panels: Panels) =
    multiTool.set(MultiTool.PendingOperation)

    confirmationDiv.set:
      Some:
        val selectedFiles = treeNodeManager.selected.now()

        def toTarget(target: SafePath)(p: SafePath) = p -> (target ++ p.name)

        confirmation(s"${selectedFiles.size} files copied. Browse to the target folder and press Paste", "Paste", () =>
          val target = treeNodeManager.directory.now()
          if move
          then moveFiles(selectedFiles, target)
          else copyFiles(selectedFiles, target)
        )


  def copyOrTrashTool(using api: ServerAPI, basePath: BasePath, panels: Panels) =
    div(
      paddingTop := "20px", height := "70px", flexRow, alignItems.center, color.white, justifyContent.spaceBetween,
      children <-- (commitable.signal combineWith addable.signal combineWith gitFolder.signal combineWith multiTool.signal).map: (co, ad, gf, mt) =>
        val selected = treeNodeManager.selected
        val isSelectionEmpty = selected.signal.map {
          _.isEmpty
        }

        def disableIfEmptyCls = cls <-- isSelectionEmpty.map: se =>
          if se then "disable" else ""


        def commit =
          val processing: Var[Boolean] = Var(false)

          def doCommit =
            val messageInput = inputTag().amend(
              placeholder := "Commit message", marginRight := "10",
              inContext { ctx =>
                if mt == MultiTool.Git then ctx.ref.focus()
                emptyMod
              }
            )
            confirmationDiv.set(
              Some(
                confirmationWithMessage(messageInput, "Commit",
                  () =>
                    val target = treeNodeManager.directory.now()
                    val commitMsg = messageInput.ref.value
                    if !commitMsg.isEmpty
                    then
                      processing.set(true)
                      api.commitFiles(selected.now(), commitMsg).foreach: _ =>
                        processing.set(false)
                        refresh
                        closeMultiTool
                )
              )
            )

          div(
            child <-- processing.signal.map: p =>
              p match
                case true => Waiter.waiter("white")
                case false =>
                  div(OMTags.glyph_commit, "commit", fileActionItems, verticalLine, cls := "glyphitem popover-item", onClick --> { _ => doCommit })
          )

        def push =
          val processing: Var[Boolean] = Var(false)
          div(fileActionItems, verticalLine, cls := "glyphitem popover-item",
            child <-- processing.signal.map: p =>
              p match
                case true => Waiter.waiter("white")
                case false =>
                  div(OMTags.glyph_push, "push", flexColumn, alignItems.center, onClick --> { _ =>
                    processing.set(true)
                    api.push(treeNodeManager.directory.now()).foreach:
                      case PushStatus.Ok =>
                        processing.set(false)
                        confirmationDiv.set(Some(info("Push successful")))
                      case PushStatus.AuthenticationRequired =>
                        processing.set(false)
                        confirmationDiv.set(Some(info("Push failed, an authentication is required")))
                      case PushStatus.Failed =>
                        processing.set(false)
                        confirmationDiv.set(Some(info("Push failed")))
                  })
          )

        def pull =
          val processing: Var[Boolean] = Var(false)

          div(fileActionItems, verticalLine, cls := "glyphitem popover-item",
            child <-- processing.signal.map: p =>
              p match
                case true => Waiter.waiter("white")
                case false =>
                  div(OMTags.glyph_pull, "pull", flexColumn, alignItems.center,
                    onClick --> { _ =>
                      processing.set(true)
                      api.pull(treeNodeManager.directory.now()).foreach:
                        case MergeStatus.ChangeToBeResolved =>
                          processing.set(false)
                          confirmationDiv.set(Some(info("Merge impossible, first revert or commit your changes.")))
                        case MergeStatus.ConnectionFailed =>
                          processing.set(false)
                          confirmationDiv.set(Some(info("Connection to server impossible.")))
                        case _ =>
                          processing.set(false)
                          closeMultiTool
                    }
                  )
          )

        if (mt == MultiTool.On)
          Seq(
            iconAction(glyphItemize(OMTags.glyph_copy), "copy", () => copy(false))
              .amend(verticalLine, disableIfEmptyCls),
            iconAction(glyphItemize(OMTags.glyph_move), "move", () => copy(true))
              .amend(verticalLine, disableIfEmptyCls),
            iconAction(glyphItemize(glyph_download), "download", () => archiveFiles(selected.now()))
              .amend(verticalLine, disableIfEmptyCls),
            iconAction(glyphItemize(glyph_trash), "delete", () =>
              confirmationDiv.set(
                Some(confirmation(s"Delete ${treeNodeManager.selected.now().size} files ?", "OK", () =>
                  CoreUtils.trashNodes(this, treeNodeManager.selected.now()).andThen { _ => closeMultiTool }
                ))
              )
            ).amend(disableIfEmptyCls)
          )
        else if (mt == MultiTool.Git)
          Seq(
            if !ad.isEmpty
            then iconAction(glyphItemize(OMTags.glyph_addFile), "add", () =>
              confirmationDiv.set(
                Some(confirmation(s"Add ? ${treeNodeManager.selected.now().size} files ?", "OK", () =>
                  api.addFiles(treeNodeManager.selected.now()).andThen { _ => closeMultiTool }
                ))
              )
            ).amend(verticalLine)
            else emptyNode
            ,
            if !co.isEmpty
            then commit
            else emptyNode
            ,
            pull,
            push,
            if !co.isEmpty
            then div(OMTags.glyph_stash, fileActionItems, "stash", cls := "glyphitem popover-item", onClick --> { _ =>
              confirmationDiv.set(
                Some(confirmation("Stash changes ?", "OK", () =>
                  api.stash(treeNodeManager.directory.now()).andThen { _ => closeMultiTool }
                ))
              )
            }).amend(verticalLine)
            else emptyNode,
            if gf
            then div(OMTags.glyph_stash_pop, fileActionItems, "pop", cls := "glyphitem popover-item", onClick --> { _ =>
              confirmationDiv.set(
                Some(confirmation("Pop stashed changes ?", "OK", () =>
                  api.stashPop(treeNodeManager.directory.now()).foreach:
                    case MergeStatus.ChangeToBeResolved =>
                      confirmationDiv.set(Some(info("Merge impossible, first revert or commit your changes.")))
                    case _ => closeMultiTool
                ))
              )
            }).amend(if co.isEmpty then emptyMod else verticalLine)
            else emptyNode
            ,
            if !co.isEmpty
            then iconAction(glyphItemize(OMTags.glyph_rollback), "revert", () =>
              confirmationDiv.set(
                Some(confirmation(s"Revert changes ? ${treeNodeManager.selected.now().size} files ?", "OK", () =>
                  api.revertFiles(treeNodeManager.selected.now()).andThen { _ => closeMultiTool }
                ))
              )
            )
            else emptyNode
          )
        else Seq(emptyNode)
    )

  def closeMultiTool =
    treeNodeManager.clearSelection
    multiTool.set(MultiTool.Off)
    confirmationDiv.set(None)

  val multiTool: Var[MultiTool] = Var(MultiTool.Off)

  def initMultiTool(multiToolMode: MultiTool) =
    multiTool.update:
      case MultiTool.Off => multiToolMode
      case _ =>
        confirmationDiv.set(None)
        treeNodeManager.clearSelection
        MultiTool.Off

    multiTool.now() match
      case MultiTool.Off => refresh
      case _ =>

  def fileControler(using panels: Panels, api: ServerAPI, basePath: BasePath) =
    div(
      cls := "file-content",
      child <-- treeNodeManager.directory.signal.map { curr =>
        val parent = curr.parent
        div(
          cls := "tree-path navbar-item",
          goToDirButton(treeNodeManager.root).amend(OMTags.glyph_house, cls := "treePathItems", fontSize := "20", marginLeft := "10px"),
          Seq(parent.parent, parent, curr).filterNot { sp =>
            sp.isEmpty || sp == treeNodeManager.root
          }.map { sp =>
            goToDirButton(sp, s"${sp.name} / ").amend(marginLeft := "10")
          },
          div(glyph_plus, cls <-- plusFile.signal.map { pf =>
            "plus-button" + {
              if (pf) " selected" else ""
            }
          }, onClick --> { _ =>
            plusFile.update(pf =>
              if !pf
              then {
                newNode.set("")
                focused.set(true)
              }
              !pf
            )
          }),
        )
      },
      div(
        marginTop := "50", flexRow, alignItems.center,
        opacity <-- plusFile.signal.map { pf => if pf then 0.5 else 1 },
        child <--
          gitFolder.signal.map: gf =>
            if gf
            then {
              Icon(
                _.name := "square-git",
                _.family := "brands",
                _.onClick --> { _ =>
                  initMultiTool(MultiTool.Git)
                }
              )(
                color.white,
                cursor.pointer,
                fontSize := "30"
              )
            } else emptyNode
        ,
        Icon(
          _.name := "ellipsis-vertical",
          _.onClick --> { _ =>
            initMultiTool(MultiTool.On)
          })(
          color.white,
          cursor.pointer,
          marginLeft := "10px",
          marginRight := "20px"),
        div(glyph_refresh, color.white, cursor.pointer, onClick --> { _ => refresh }),
        fileToolBar.filterTool,
        fileToolBar.gitTools,
        fileToolBar.sortingGroup
      ),
      plusFile.signal.expand(createFileTool),
      child <--
        confirmationDiv.signal.map:
          case Some(d) => div(paddingTop := "30px", flexRow, alignItems.center, color.white, justifyContent.spaceBetween, d)
          case None => multiTool.signal.map(_ != MultiTool.Off).expand(copyOrTrashTool)
      ,
      plusFile.toObservable --> Observer[Boolean]: v =>
        if !v then directoryToggle.toggled.set(false)
    )

  def downloadFile(safePath: SafePath, hash: Boolean)(using api: ServerAPI, basePath: BasePath) =
    api.download(
      safePath,
      (p: ProcessState) => {
        transferring.set(p)
      },
      hash = hash
    )


  def goToDirButton(safePath: SafePath, name: String = "")(using panels: Panels, api: ServerAPI, basePath: BasePath): HtmlElement = {
    div(cls := "treePathItems", marginLeft := "5px", fontSize := "16", name,
      onClick --> { _ =>
        clearErrorView(Some(safePath))
        treeNodeManager.switch(safePath)
      },
      dropPairs,
      onDrop --> { e =>
        e.dataTransfer
        e.preventDefault()
        dropAction(safePath, true)
      }
    )
  }

  def clearFileFinder =
    treeNodeManager.resetFileFinder
    fileToolBar.searchValue.set("")
    fileToolBar.focused.set(false)

  private def treeView(using panels: Panels, pluginServices: PluginServices, api: ServerAPI, basePath: BasePath, plugins: GUIPlugins, notificationAPI: NotificationService): Div =
    val size = Var(100)
    lazy val tree: Div = div(
      cls := "file-scrollable-content",
      overflow <-- openFileTree.signal.map(oft => if (oft) "auto" else "hidden"),
      children <--
        (treeNodeManager.directory.signal combineWith treeNodeManager.findFilesContaining.signal combineWith multiTool.signal combineWith treeNodeManager.fileSorting.signal combineWith update.signal combineWith size.signal).flatMapSwitch { (currentDir, findString, foundFiles, multiTool, fileSorting, _, sizeValue) =>
          EventStream.fromFuture(
            api.listFiles(currentDir, fileSorting.copy(size = Some(sizeValue)), withHidden = false, directorySize = true).map(Some(_)), true
          ).toSignal(None).map {
            case None =>
              Seq(
                i(cls := "bi bi-hourglass-split", marginLeft := "250", textAlign := "center")
              )
            case Some(nodes) =>
              val content =
                if foundFiles.nonEmpty
                then {
                  foundFiles.map { (sp, isDir) =>
                    div(s"${sp.normalizedPathString}", cls := "findFile",
                      onClick --> { _ =>
                        val switchTarget = if isDir then sp else sp.parent
                        treeNodeManager.switch(switchTarget)
                        displayNode(sp)
                      }
                    )
                  }
                } else if currentDir == treeNodeManager.root && nodes.data.isEmpty
                then Seq(div("Create a first OpenMOLE script (.oms)", cls := "message"))
                else
                  val checked =
                    if multiTool == MultiTool.On || multiTool == MultiTool.Git
                    then
                      Checkbox(
                        _.size.small,
                        _.checked := false,
                        _.inContext { ctx =>
                          onClick --> { _ =>
                            treeNodeManager.switchAllSelection(nodes.data.map { tn => currentDir ++ tn.name }, ctx.ref.checked)
                          }
                        },
                        _.cls := "file0",
                        _.marginBottom := "15px"
                      )()
                    else emptyNode
                  fileToolBar.gitBranchList.set(nodes.branchData)
                  commitable.set(nodes.data.map(d => d.name -> d.gitStatus).filter(x => x._2.contains(Untracked) || x._2.contains(Conflicting) || x._2.contains(Modified)).map(_._1))
                  addable.set(nodes.data.map(d => d.name -> d.gitStatus).filter(x => x._2.contains(Untracked)).map(_._1))
                  gitFolder.set(nodes.data.headOption.map(tn => tn.gitStatus.isDefined && tn.gitStatus != Some(GitStatus.Root)).getOrElse(false))
                  checked +: nodes.data.zipWithIndex.flatMap { (tn, id) => Seq(drawNode(TreeNode.fromTreeNodeData(tn), id, tree).render) }

              def more =
                if nodes.listed < nodes.total
                then
                  Seq(
                    div(position := "absolute", bottom := "20", left := "250", cursor.pointer, textAlign := "center",
                      i(cls := "bi bi-plus"),
                      br(),
                      i(fontSize := "12", s"${nodes.listed}/${nodes.total}"),
                      onClick --> { _ => size.update(_ * 2) }
                    )
                  )
                else Seq()

              if multiTool == MultiTool.Off
              then
                val upper = goToDirButton(currentDir.parent).amend("..", marginLeft := "30px", fontSize := "25px", paddingBottom := "14px", marginBottom := "4px", background := "#795c85", cls := "dir")
                upper +: (content ++ more)
              else (content ++ more)
          }
        }

      ,
      treeNodeManager.directory.toObservable --> Observer { _ => size.set(100) }
    )
    tree

  def clearCurrentErrorView(using panels: Panels) =
    clearErrorView(panels.tabContent.activeTab.now().map(_.safePath))

  def clearErrorView(safePath: Option[SafePath])(using panels: Panels) =
    for
      path <- safePath
      editor <- panels.tabContent.editorPanelUI(path)
    do editor.unsetErrors

  def treeViewOrErrors(using panels: Panels, pluginServices: PluginServices, api: ServerAPI, basePath: BasePath, plugins: GUIPlugins, notificationAPI: NotificationService): Div =

    def scriptErrorSignal(using panels: Panels): Signal[Option[String]] =
      panels.tabContent.activeTab.signal.flatMapSwitch:
        case None => Signal.fromValue(None)
        case Some(current) =>
          panels.tabContent.editorPanelUI(current.safePath) match
            case Some(editor) => editor.errorMessage.signal
            case None => Signal.fromValue(None)

    def errorView(message: String) =
      div(display.flex, cls := "scriptError",
        textArea(
          flexRow,
          message,
          cls := "errorTextArea",
        ),
        span(
          flexDirection.row, alignItems.center,
          cls := "close-button close-button-tab bi-x", color.white, marginLeft := "5px",
          onClick --> { e => panels.treeNodePanel.clearCurrentErrorView }
        )
      )

    div(
      child <--
        scriptErrorSignal.map:
          case Some(m) => errorView(m)
          case _ => div()
      , treeView
    )

  def displayNode(safePath: SafePath, refresh: Boolean = false)(using panels: Panels, api: ServerAPI, basePath: BasePath, plugins: GUIPlugins, pluginServices: PluginServices, notificationAPI: NotificationService): Unit =
    if refresh then panels.tabContent.removeTab(safePath)
    files.FileDisplayer.display(safePath)

  def displayNode(tn: TreeNode)(using panels: Panels, api: ServerAPI, basePath: BasePath, plugins: GUIPlugins, pluginServices: PluginServices, notificationAPI: NotificationService): Unit =
    tn match
      case tn: TreeNode.File =>
        val tnSafePath = treeNodeManager.directory.now() ++ tn.name
        displayNode(tnSafePath)
      case _ =>

  val currentSafePath: Var[Option[SafePath]] = Var(None)
  val currentLine = Var(-1)

  def timeOrSize(tn: TreeNode): HtmlElement =
    treeNodeManager.fileSorting.now().listSorting match
      case ListSorting.TimeSorting => div(CoreUtils.longTimeToString(tn.time))
      case _ =>
        tn match
          case d: TreeNode.Directory =>
            d.size match
              case Some(s) => div(CoreUtils.readableByteCountAsString(s))
              case None => i(cls := "bi bi-folder")
          case f: TreeNode.File => div(CoreUtils.readableByteCountAsString(f.size))


  def fileClick(todo: () => Unit)(using api: ServerAPI, basePath: BasePath) =
    onClick --> { _ =>
      plusFile.set(false)
      val currentMultiTool = multiTool.signal.now()
      if (currentMultiTool == MultiTool.Off || currentMultiTool == MultiTool.PendingOperation) todo()
      //treeNodeManager.computeCurrentSons
    }

  case class ReactiveLine(id: Int, tn: TreeNode, treeNodeType: TreeNodeType, todo: () => Unit, tree: Div) {
    val tnSafePath = treeNodeManager.directory.now() ++ tn.name

    def isSelected(selection: Seq[SafePath]) = selection.contains(tnSafePath)

    def dirBox(tn: TreeNode)(using plugins: GUIPlugins) =
      div(
        child <-- multiTool.signal.combineWith(treeNodeManager.selected.signal).map { case (mcot, selected) =>
          if (mcot == MultiTool.On || mcot == MultiTool.Git) Checkbox(_.size.small, _.checked := isSelected(selected))().amend(onClick --> { _ =>
            treeNodeManager.switchSelection(tnSafePath)
          })
          else {
            tn match
              case _: TreeNode.Directory =>
                tn.gitStatus match
                  case Some(GitStatus.Root) => Icon(_.name := "square-git", _.family := "brands")(marginLeft := "-5px", fontSize := "25px") //div(cls := "specific-file git", cursor.pointer)
                  case _ => div(cls := "dir bi-plus", cursor.pointer)
              case f: TreeNode.File =>
                if (f.pluginState.isPlugin)
                then
                  div("P", cls := "specific-file" + {
                    if (f.pluginState.isPlugged) " plugged"
                    else " unplugged"
                  })
                else
                  FileContentType(tnSafePath) match
                    case FileContentType.OpenMOLEScript => div("S", cls := "specific-file oms")
                    case FileContentType.OpenMOLEResult => div("R", cls := "specific-file omr")
                    case _ => emptyNode
          }
        }
      )


    def toolBox(using api: ServerAPI, basePath: BasePath, panels: Panels, plugins: GUIPlugins) =
      val showExecution = () => ExecutionPanel.open
      FileToolBox(
        tnSafePath,
        showExecution,
        tn match
          case f: TreeNode.File => PluginState(f.pluginState.isPlugin, f.pluginState.isPlugged)
          case _ => PluginState(false, false),
        isDirectory = tn.isDirectory
      )

    def gitDivStatus(tn: TreeNode) =
      tn.gitStatus match
        case Some(GitStatus.Modified) => "git-status-modified"
        case Some(GitStatus.Untracked) => "git-status-untracked"
        case Some(GitStatus.Conflicting) => "git-status-conflicting"
        case _ => ""

    def render(using panels: Panels, api: ServerAPI, basePath: BasePath, plugins: GUIPlugins, pluginServices: PluginServices, notificationAPI: NotificationService): HtmlElement =
      val hovered = Var(false)
      div(display.flex, flexDirection.column,
        onMouseOver --> { ev => hovered.set(true) },
        onMouseLeave --> { ev => hovered.set(false) },
          div(display.flex, alignItems.center, lineHeight := "30px",
          backgroundColor <-- treeNodeManager.selected.signal.combineWith(hovered.signal).map { case (s, h) =>
            if (isSelected(s)) "#795c85"
            else if (h) "#778899"
            else ""
          },
          dropPairs,
          onDragStart --> { e =>
            e.dataTransfer.setData("text/plain", "nothing") //  FIREFOX TRICK
            draggedNode.set(Some(tnSafePath))
          },
          onDrop --> { e =>
            e.dataTransfer
            e.preventDefault()
            dropAction(treeNodeManager.directory.now() ++ tn.name, TreeNode.isDirectory(tn))
          },
          dirBox(tn).amend(cls := "file0", fileClick(todo), draggable := true),
          div(tn.name,
            cls("cursor-pointer") <-- multiTool.signal.map { mt =>
              mt == MultiTool.Off || mt == MultiTool.PendingOperation
            },
            cls := s"file1 ${gitDivStatus(tn)}", fileClick(todo), draggable := true
          ),
          child <-- multiTool.signal.map:
            case On => div()
            case _ => i(timeOrSize(tn), cls := "file2")
          ,
          child <--
            multiTool.signal.map:
              case On | Git => emptyNode
              case _ =>
                Icon(
                  _.name := "ellipsis-vertical",
                  _.onClick --> { _ =>
                    currentSafePath.set(Some(tnSafePath))
                    currentLine.update(cl => if cl == id then -1 else id)
                    if (id > 19) tree.ref.scrollTop = tree.ref.scrollHeight - 80
                  })(
                  fontSize.px(20),
                  color := "#fff",
                  marginLeft := "20px",
                  marginRight := "10px",
                  cursor.pointer)
        ),
        currentLine.signal.map { i => i == id }.expand(toolBox.contentRoot),
        treeNodeManager.directory.toObservable --> Observer { _ => currentLine.set(-1) }
      )
  }

  def dropPairs = Seq(
    draggable := true,
    onDragEnter --> { e =>
      val el = e.target.asInstanceOf[HTMLElement]
      val style = new CSSStyleDeclaration()
      style.backgroundColor = "red"
      el.style = style
    },
    onDragLeave --> { e =>
      val style = new CSSStyleDeclaration
      style.backgroundColor = "transparent"
      e.target.asInstanceOf[HTMLElement].style = style
    },
    onDragOver --> { e =>
      e.dataTransfer.dropEffect = org.scalajs.dom.DataTransferDropEffectKind.move
      e.preventDefault()
    }
  )

  def dropAction(to: SafePath, isDir: Boolean)(using panels: Panels, api: ServerAPI, basePath: BasePath) =
    draggedNode.now().foreach: dragged =>
      if isDir && dragged != to
      then moveFiles(Seq(dragged), to)
    draggedNode.set(None)

  def drawNode(node: TreeNode, i: Int, tree: Div)(using panels: Panels, plugins: GUIPlugins, api: ServerAPI, basePath: BasePath, pluginServices: PluginServices, notificationAPI: NotificationService) =
    node match
      case fn: TreeNode.File =>
        ReactiveLine(i, fn, TreeNodeType.File, () => displayNode(fn), tree)
      case dn: TreeNode.Directory =>
        ReactiveLine(
          i,
          dn,
          TreeNodeType.Folder,
          () =>
            treeNodeManager.switch(dn.name)
            treeWarning.set(true),
          tree
        )

