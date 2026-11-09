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

import * as OEQ from "@openequella/rest-api-client";
import { pipe } from "fp-ts/function";
import * as O from "fp-ts/Option";
import {
  type ReactNode,
  useCallback,
  useContext,
  useMemo,
  useState,
} from "react";
import { useLocation } from "react-router";
import { AppContext } from "../mainui/App";
import { NEW_FAVOURITES_PATH } from "../mainui/routes";
import type { TemplateUpdateProps } from "../mainui/Template";
import {
  FavouritesType,
  searchFavouriteItems,
} from "../modules/FavouriteModule";
import type { SearchOptions } from "../modules/SearchModule";
import GallerySearchResult from "../search/components/GallerySearchResult";
import {
  type InitialSearchConfig,
  Search,
  SearchPageHistoryState,
} from "../search/Search";
import { SearchPageBody } from "../search/SearchPageBody";
import {
  defaultPagedSearchResult,
  defaultSearchPageRefinePanelConfig,
  isFavouriteSearches,
  isGalleryItems,
  isListItems,
  SearchContext,
  type SearchContextProps,
  type SearchPageOptions,
  type SearchPageRefinePanelConfig,
} from "../search/SearchPageHelper";
import type { SearchPageSearchResult } from "../search/SearchPageReducer";
import { updateHistoryState } from "../util/history";
import { languageStrings } from "../util/langstrings";
import FavouritesSelector from "./components/FavouritesSelector";
import {
  defaultFavouritesPageOptions,
  favouritesItemsResult,
  favouritesPageHeaderConfig,
  favouritesSearchesResult,
  favouritesSearchRefinePanelConfig,
  getInitialFavouritesType,
  isFavouritesResources,
  listFavouriteSearches,
  SORT_ORDER_ADDED_AT,
} from "./FavouritesPageHelper";

const { title } = languageStrings.favourites;
const { title: favouritesSelectorTitle } =
  languageStrings.favourites.favouritesSelector;

// The page does not support classifications: it shows no classification panel, and its searches
// never list them.
const ENABLE_CLASSIFICATION = false;

const FavouritesPage = ({ updateTemplate }: TemplateUpdateProps) => {
  const { currentUser } = useContext(AppContext);

  const location = useLocation();
  const favouritesHistoryState = location.state as
    SearchPageHistoryState<FavouritesType> | undefined;
  const [favouritesType, setFavouritesType] = useState<FavouritesType>(
    getInitialFavouritesType(favouritesHistoryState, location.search),
  );

  const initialSearchConfig = useMemo<InitialSearchConfig>(() => {
    const customiseInitialSearchOptions = (
      searchPageOptions: SearchPageOptions,
    ): SearchPageOptions => ({
      ...searchPageOptions,
      sortOrder: SORT_ORDER_ADDED_AT,
    });

    return {
      ready: currentUser !== undefined,
      listInitialClassifications: ENABLE_CLASSIFICATION,
      customiseInitialSearchOptions,
    };
  }, [currentUser]);

  const onFavouritesTypeChangeBuilder =
    ({ search }: SearchContextProps) =>
    (value: FavouritesType) => {
      setFavouritesType(value);
      updateHistoryState<SearchPageHistoryState<FavouritesType>>({
        customData: { favouritesType: value },
      });
      search(defaultFavouritesPageOptions, ENABLE_CLASSIFICATION);
    };

  const favouritesPageRefinePanelConfig = (
    searchContextProps: SearchContextProps,
  ): SearchPageRefinePanelConfig => {
    const defaultSearchConfig = isFavouritesResources(favouritesType)
      ? defaultSearchPageRefinePanelConfig
      : favouritesSearchRefinePanelConfig;

    return {
      ...defaultSearchConfig,
      enableAdvancedSearchSelector: false,
      enableRemoteSearchSelector: false,
      enableDateRangeSelector: true,
      customRefinePanelControl: [
        {
          idSuffix: "FavouritesSelector",
          title: favouritesSelectorTitle,
          component: (
            <FavouritesSelector
              value={favouritesType}
              onChange={onFavouritesTypeChangeBuilder(searchContextProps)}
            />
          ),
          alwaysVisible: true,
        },
      ],
    };
  };

  // Provider used by Search when in list mode to fetch favourite items.
  const listFavouriteResources = useCallback(
    async (searchOptions: SearchOptions): Promise<SearchPageSearchResult> =>
      pipe(
        O.fromNullable(currentUser),
        O.match(
          () => Promise.resolve(defaultPagedSearchResult),
          (user) => searchFavouriteItems(searchOptions, user),
        ),
        async (result) => ({
          from: "item-search",
          content: await result,
        }),
      ),
    [currentUser],
  );

  // Provider used by Search when in gallery mode to fetch favourite items.
  const gallerySearchFavouriteResources = useCallback(
    async (
      searchOptions: SearchOptions,
    ): Promise<OEQ.Search.SearchResult<OEQ.Search.SearchResultItem>> =>
      pipe(
        O.fromNullable(currentUser),
        O.match(
          () => Promise.resolve(defaultPagedSearchResult),
          (user) => searchFavouriteItems(searchOptions, user),
        ),
      ),
    [currentUser],
  );

  // Refresh the search results when an item or search is removed from favourites.
  const buildOnFavouriteRemoved =
    ({ search, searchState }: SearchContextProps) =>
    () =>
      search(searchState.options, ENABLE_CLASSIFICATION);

  const renderCustomSearchResult =
    (searchContextProps: SearchContextProps) =>
    (pageResult: SearchPageSearchResult): ReactNode => {
      const {
        from,
        content: { results: searchResults, highlight },
      } = pageResult;

      if (searchResults.length < 1) {
        return undefined;
      }

      if (isListItems(from, searchResults)) {
        return favouritesItemsResult(
          searchResults,
          highlight,
          buildOnFavouriteRemoved(searchContextProps),
        );
      } else if (isGalleryItems(from, searchResults)) {
        return <GallerySearchResult items={searchResults} />;
      } else if (isFavouriteSearches(from, searchResults)) {
        return favouritesSearchesResult(
          searchResults,
          highlight,
          buildOnFavouriteRemoved(searchContextProps),
        );
      }

      throw new TypeError("Unexpected display mode for favourites result");
    };

  return (
    <Search
      updateTemplate={updateTemplate}
      initialSearchConfig={initialSearchConfig}
      pageTitle={title}
      listModeSearchProvider={
        isFavouritesResources(favouritesType)
          ? listFavouriteResources
          : listFavouriteSearches
      }
      galleryModeSearchItemsProvider={gallerySearchFavouriteResources}
    >
      <SearchContext.Consumer>
        {(searchContextProps: SearchContextProps) => (
          <SearchPageBody
            pathname={NEW_FAVOURITES_PATH}
            headerConfig={favouritesPageHeaderConfig(favouritesType)}
            refinePanelConfig={favouritesPageRefinePanelConfig(
              searchContextProps,
            )}
            customRenderSearchResults={renderCustomSearchResult(
              searchContextProps,
            )}
            enableClassification={ENABLE_CLASSIFICATION}
            searchBarConfig={
              !isFavouritesResources(favouritesType)
                ? { enableWildcardToggle: false }
                : undefined
            }
          />
        )}
      </SearchContext.Consumer>
    </Search>
  );
};

export default FavouritesPage;
