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
import {
  Button,
  Card,
  CardActions,
  CardContent,
  DialogContent,
  DialogContentText,
  TextField,
} from "@mui/material";
import Dialog from "@mui/material/Dialog";
import DialogActions from "@mui/material/DialogActions";
import DialogTitle from "@mui/material/DialogTitle";
import { AxiosError, AxiosResponse } from "axios";
import { useEffect, useImperativeHandle, useState } from "react";
import SettingsListHeading from "../components/SettingsListHeading";
import {
  clearPostLoginNotice,
  getPostLoginNotice,
  strings,
  submitPostLoginNotice,
} from "../modules/LoginNoticeModule";
import { commonString } from "../util/commonstrings";
import { LoginNoticeConfiguratorProps } from "./LoginNoticeConfigurator";

/**
 * Edits the notice shown to users after they log in.
 */
const PostLoginNoticeConfigurator = ({
  handleError,
  preventNav,
  ref,
}: LoginNoticeConfiguratorProps) => {
  const [postNotice, setPostNotice] = useState("");
  const [dbPostNotice, setDbPostNotice] = useState("");
  const [clearStaged, setClearStaged] = useState(false);

  useEffect(() => {
    getPostLoginNotice()
      .then((response: AxiosResponse) => {
        setDbPostNotice(response.data);
        setPostNotice(response.data);
      })
      .catch((error: AxiosError) => handleError(error));
  }, [handleError]);

  useImperativeHandle(
    ref,
    () => ({
      save: () =>
        (postNotice
          ? submitPostLoginNotice(postNotice)
          : clearPostLoginNotice()
        ).then(() => setDbPostNotice(postNotice)),
    }),
    [postNotice],
  );

  const handleClearPostNotice = () => {
    setPostNotice("");
    setClearStaged(false);
    preventNav(true);
  };

  const handlePostTextFieldChange = (
    e: HTMLInputElement | HTMLTextAreaElement | HTMLSelectElement,
  ) => {
    setPostNotice(e.value);
    preventNav(e.value !== dbPostNotice);
  };

  return (
    <>
      <Card>
        <CardContent>
          <SettingsListHeading heading={strings.postLogin.title} />
          <TextField
            id="postNoticeField"
            variant="outlined"
            minRows="12"
            maxRows="35"
            multiline
            fullWidth
            placeholder={strings.postLogin.description}
            onChange={(e) => handlePostTextFieldChange(e.target)}
            value={postNotice}
          />
        </CardContent>

        <CardActions>
          <Button
            id="postClearButton"
            disabled={dbPostNotice === ""}
            onClick={() => setClearStaged(true)}
            variant="text"
          >
            {commonString.action.clear}
          </Button>
        </CardActions>
      </Card>

      <Dialog open={clearStaged} onClose={() => setClearStaged(false)}>
        <DialogTitle>{strings.clear.title}</DialogTitle>
        <DialogContent>
          <DialogContentText>{strings.clear.confirm}</DialogContentText>
        </DialogContent>
        <DialogActions>
          <Button id="okToClear" onClick={handleClearPostNotice}>
            {commonString.action.ok}
          </Button>
          <Button id="cancelClear" onClick={() => setClearStaged(false)}>
            {commonString.action.cancel}
          </Button>
        </DialogActions>
      </Dialog>
    </>
  );
};

export default PostLoginNoticeConfigurator;
