/*
 * Licensed to The Apereo Foundation under one or more contributor license
 * agreements. See the NOTICE file distributed with this work for additional
 * information regarding copyright ownership.
 *
 * The Apereo Foundation licenses this file to you under the Apache License,
 * Version 2.0, (the "License"); you may not use this file except in compliance
 * with the License. You may obtain a copy of the License at:
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
import AddCircleIcon from "@mui/icons-material/AddCircle";
import { getRenderData } from "../AppConfig";
import { LabelledIconButton } from "../components/LabelledIconButton";

interface FileUploaderAddButtonProps {
  /**
   * ID of the button.
   */
  id: string;
  /**
   * Text of the button.
   */
  text: string;
  /**
   * Handler for clicking the button.
   */
  onClick: () => void;
}

/**
 * An Icon button for adding content to a file uploader. In Old UI, this is achieved by legacy CSS
 * styles. In New UI, use component LabelledIconButton. The reason for using '<a>' for Old UI is
 * because the legacy style 'add' only applies to '<a>'.
 */
export const FileUploaderAddButton = ({
  id,
  text,
  onClick,
}: FileUploaderAddButtonProps) =>
  getRenderData()?.newUI ? (
    <LabelledIconButton
      id={id}
      onClick={onClick}
      buttonText={text}
      icon={<AddCircleIcon />}
      color="primary"
    />
  ) : (
    // eslint-disable-next-line jsx-a11y-x/anchor-is-valid,jsx-a11y-x/click-events-have-key-events,jsx-a11y-x/no-static-element-interactions -- the legacy 'add' style only applies to '<a>'
    <a className="add" id={id} onClick={onClick}>
      {text}
    </a>
  );
